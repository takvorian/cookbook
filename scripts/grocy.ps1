<#
.SYNOPSIS
    Maintains the pantry in Grocy: master data, purchases, inventory and stock.

.DESCRIPTION
    Grocy URL and API key come from git config (once per machine):
        git config --global grocy.url    http://<server>:9283
        git config --global grocy.apikey <key>
    Amounts are given in any unit Grocy can convert for the product (e.g. kg for a
    product kept in g); without a unit the product's stock unit is used.
    Kept ASCII-only and compatible with Windows PowerShell 5.1; JSON files are UTF-8.

    Setup file (idempotent, existing names are kept):
        { "units": [ { "name": "g", "plural": "g" } ],
          "locations": [ "Kuehlschrank" ],
          "conversions": [ { "from": "kg", "to": "g", "factor": 1000 } ],
          "products": [ { "name": "Zwiebeln", "location": "Vorratsschrank", "unit": "g", "bestBeforeDays": 30,
                          "conversions": [ { "from": "Stueck", "factor": 80 } ] } ] }
    Purchase / inventory file:
        [ { "product": "Moehren", "amount": 1, "unit": "kg", "bestBefore": "2026-12-20" } ]

.EXAMPLE
    .\grocy.ps1 -Setup stammdaten.json
    .\grocy.ps1 -Purchase einkauf.json
    .\grocy.ps1 -Inventory inventur.json
    .\grocy.ps1 -Stock
    .\grocy.ps1 -Expiring -Days 60
    .\grocy.ps1 -Products
    .\grocy.ps1 -ShoppingList
#>
[CmdletBinding(DefaultParameterSetName = 'Stock')]
param(
    [Parameter(Mandatory, ParameterSetName = 'Setup')]
    [string] $Setup,

    [Parameter(Mandatory, ParameterSetName = 'Purchase')]
    [Alias('Einkauf')]
    [string] $Purchase,

    [Parameter(Mandatory, ParameterSetName = 'Inventory')]
    [Alias('Inventur')]
    [string] $Inventory,

    [Parameter(ParameterSetName = 'Stock')]
    [Alias('Bestand')]
    [switch] $Stock,

    # Lists every batch that is past its date or will be within -Days, oldest first.
    [Parameter(Mandatory, ParameterSetName = 'Expiring')]
    [Alias('Ablaufend')]
    [switch] $Expiring,

    [Parameter(ParameterSetName = 'Expiring')]
    [ValidateRange(0, 3650)]
    [int] $Days = 60,

    [Parameter(Mandatory, ParameterSetName = 'Products')]
    [switch] $Products,

    [Parameter(Mandatory, ParameterSetName = 'ShoppingList')]
    [Alias('Einkaufsliste')]
    [switch] $ShoppingList
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Get-GrocySetting([string] $Name) {
    # GROCY_URL / GROCY_APIKEY override git config, e.g. to try a test instance.
    $value = [Environment]::GetEnvironmentVariable("GROCY_$($Name.ToUpperInvariant())")
    if (-not $value) {
        $value = git config --global --get "grocy.$Name"
    }
    if (-not $value) {
        throw "Missing setting: git config --global grocy.$Name <value>"
    }
    return $value.Trim()
}

function Read-JsonFile([string] $Path) {
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "File not found: $Path"
    }
    # Read as UTF-8 explicitly; PowerShell 5.1 would otherwise assume the ANSI code page.
    $parsed = [System.IO.File]::ReadAllText((Resolve-Path -LiteralPath $Path), [System.Text.Encoding]::UTF8) | ConvertFrom-Json
    # PowerShell 5.1 emits a JSON array as one object; returning the variable unrolls it into its items.
    return $parsed
}

function Invoke-Grocy([string] $Method, [string] $Path, $Body = $null) {
    $baseUrl = (Get-GrocySetting 'url').TrimEnd('/')
    $parameters = @{
        UseBasicParsing = $true
        Method          = $Method
        Uri             = "$baseUrl/api$Path"
        Headers         = @{ 'GROCY-API-KEY' = (Get-GrocySetting 'apikey') }
    }
    if ($null -ne $Body) {
        # Grocy rejects any content type but exactly application/json; the body is UTF-8 anyway.
        $parameters.ContentType = 'application/json'
        $parameters.Body = [System.Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 5 -Compress))
    }
    try {
        $response = Invoke-WebRequest @parameters
    } catch {
        $detail = if ($_.ErrorDetails) { $_.ErrorDetails.Message } else { '' }
        throw "Grocy $Method $Path failed: $($_.Exception.Message) $detail"
    }
    $text = [System.Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
    if ([string]::IsNullOrWhiteSpace($text)) {
        return $null
    }
    $parsed = $text | ConvertFrom-Json
    return $parsed
}

function Get-Objects([string] $Entity) {
    return Get-List "/objects/$Entity"
}

# A JSON array from Grocy as a PowerShell array; an empty one must not turn into a single $null.
function Get-List([string] $Path) {
    return ,@(Invoke-Grocy 'Get' $Path | Where-Object { $null -ne $_ })
}

function Add-GrocyObject([string] $Entity, [string] $Name, [hashtable] $Fields) {
    $existing = (Get-Objects $Entity) | Where-Object { $_.name -eq $Name } | Select-Object -First 1
    if ($existing) {
        return [long] $existing.id
    }
    $Fields.name = $Name
    $created = Invoke-Grocy 'Post' "/objects/$Entity" $Fields
    Write-Output "  + $Entity $Name" | Out-Host
    return [long] $created.created_object_id
}

function Find-ByName($Items, [string] $Name, [string] $Kind) {
    $match = @($Items | Where-Object { $_.name -eq $Name }) | Select-Object -First 1
    if (-not $match) {
        throw "Unknown $Kind '$Name'. Known: $((@($Items | ForEach-Object { $_.name }) | Sort-Object) -join ', ')"
    }
    return $match
}

function Invoke-Setup([string] $Path) {
    $data = Read-JsonFile $Path
    foreach ($unit in @($data.units)) {
        $plural = if ($unit.PSObject.Properties['plural']) { $unit.plural } else { $unit.name }
        Add-GrocyObject 'quantity_units' $unit.name @{ name_plural = $plural } | Out-Null
    }
    foreach ($location in @($data.locations)) {
        Add-GrocyObject 'locations' $location @{} | Out-Null
    }
    $units = Get-Objects 'quantity_units'
    $locations = Get-Objects 'locations'
    $conversions = Get-Objects 'quantity_unit_conversions'
    foreach ($conversion in @($data.conversions)) {
        Add-Conversion $conversions $units $null $conversion.from $conversion.to $conversion.factor
    }
    foreach ($product in @($data.products)) {
        $unitId = [long] (Find-ByName $units $product.unit 'unit').id
        $locationId = [long] (Find-ByName $locations $product.location 'location').id
        # -1 = never overdue; otherwise Grocy would date every purchase without best-before date today.
        $bestBeforeDays = if ($product.PSObject.Properties['bestBeforeDays']) { [int] $product.bestBeforeDays } else { -1 }
        $productId = Add-GrocyObject 'products' $product.name @{
            location_id = $locationId; qu_id_stock = $unitId; qu_id_purchase = $unitId
            qu_id_consume = $unitId; qu_id_price = $unitId; default_best_before_days = $bestBeforeDays
        }
        if ($product.PSObject.Properties['conversions']) {
            foreach ($conversion in @($product.conversions)) {
                Add-Conversion $conversions $units $productId $conversion.from $product.unit $conversion.factor
            }
        }
    }
    Write-Output 'Setup done.'
}

function Add-Conversion($Existing, $Units, $ProductId, [string] $From, [string] $To, [double] $Factor) {
    $fromId = [long] (Find-ByName $Units $From 'unit').id
    $toId = [long] (Find-ByName $Units $To 'unit').id
    $present = @($Existing | Where-Object {
            $_.from_qu_id -eq $fromId -and $_.to_qu_id -eq $toId -and
            (($null -eq $ProductId -and $null -eq $_.product_id) -or ($null -ne $ProductId -and $_.product_id -eq $ProductId))
        })
    if ($present.Count -gt 0) {
        return
    }
    $fields = @{ from_qu_id = $fromId; to_qu_id = $toId; factor = $Factor }
    if ($null -ne $ProductId) {
        $fields.product_id = $ProductId
    }
    Invoke-Grocy 'Post' '/objects/quantity_unit_conversions' $fields | Out-Null
    Write-Output "  + conversion 1 $From = $Factor $To" | Out-Host
}

# Converts an amount in any known unit into the product's stock unit.
function ConvertTo-StockAmount($Product, $Conversions, [double] $Amount, $Unit) {
    if (-not $Unit) {
        return $Amount
    }
    $conversion = @($Conversions | Where-Object {
            $_.product_id -eq $Product.id -and $_.to_qu_id -eq $Product.qu_id_stock -and
            ($_.from_qu_name -eq $Unit -or $_.from_qu_name_plural -eq $Unit)
        }) | Select-Object -First 1
    if (-not $conversion) {
        throw "Grocy cannot convert '$Unit' for $($Product.name); add a conversion or use the stock unit."
    }
    return $Amount * [double] $conversion.factor
}

function Get-StockUnitName($Product, $Units, [double] $Amount = 1) {
    $unit = $Units | Where-Object { $_.id -eq $Product.qu_id_stock } | Select-Object -First 1
    if ($Amount -ne 1 -and $unit.name_plural) {
        return $unit.name_plural
    }
    return $unit.name
}

function Invoke-Booking([string] $Path, [string] $Kind) {
    $items = @(Read-JsonFile $Path)
    $products = Get-Objects 'products'
    $units = Get-Objects 'quantity_units'
    $conversions = Get-List '/objects/quantity_unit_conversions_resolved'
    # Resolve everything first so that a typo books nothing.
    $bookings = foreach ($item in $items) {
        $product = Find-ByName $products $item.product 'product'
        $unit = if ($item.PSObject.Properties['unit']) { $item.unit } else { $null }
        [pscustomobject] @{
            Product    = $product
            Amount     = ConvertTo-StockAmount $product $conversions ([double] $item.amount) $unit
            BestBefore = if ($item.PSObject.Properties['bestBefore']) { $item.bestBefore } else { $null }
        }
    }
    foreach ($booking in $bookings) {
        $unitName = Get-StockUnitName $booking.Product $units $booking.Amount
        if ($Kind -eq 'purchase') {
            $body = @{ amount = $booking.Amount; transaction_type = 'purchase' }
            if ($booking.BestBefore) {
                $body.best_before_date = $booking.BestBefore
            }
            Invoke-Grocy 'Post' "/stock/products/$($booking.Product.id)/add" $body | Out-Null
            Write-Output ("+ {0} {1} {2}" -f $booking.Amount, $unitName, $booking.Product.name)
        } else {
            $body = @{ new_amount = $booking.Amount }
            Invoke-Grocy 'Post' "/stock/products/$($booking.Product.id)/inventory" $body | Out-Null
            Write-Output ("= {0} {1} {2}" -f $booking.Amount, $unitName, $booking.Product.name)
        }
    }
}

function Show-Stock {
    $units = Get-Objects 'quantity_units'
    $stock = Get-List '/stock'
    if ($stock.Count -eq 0) {
        Write-Output 'Nothing in stock.'
        return
    }
    $stock | Sort-Object { $_.product.name } | ForEach-Object {
        $due = if ($_.best_before_date -and $_.best_before_date -ne '2999-12-31') { "  (MHD $($_.best_before_date))" } else { '' }
        Write-Output ("{0,8} {1,-8} {2}{3}" -f $_.amount, (Get-StockUnitName $_.product $units $_.amount), $_.product.name, $due)
    }
}

# Unlike Show-Stock, which has one line and the earliest date per product, this shows the single batches.
function Show-Expiring([int] $WithinDays) {
    $products = Get-Objects 'products'
    $units = Get-Objects 'quantity_units'
    $locations = Get-Objects 'locations'
    $today = (Get-Date).ToString('yyyy-MM-dd')
    $limit = (Get-Date).AddDays($WithinDays).ToString('yyyy-MM-dd')
    # ISO dates sort and compare as text.
    $batches = @((Get-Objects 'stock') | Where-Object { $_.best_before_date -and $_.best_before_date -le $limit })
    if ($batches.Count -eq 0) {
        Write-Output "Nothing expires within $WithinDays days."
        return
    }
    foreach ($batch in ($batches | Sort-Object best_before_date)) {
        $product = $products | Where-Object { $_.id -eq $batch.product_id } | Select-Object -First 1
        $location = $locations | Where-Object { $_.id -eq $batch.location_id } | Select-Object -First 1
        $marks = @()
        if ($batch.best_before_date -lt $today) { $marks += 'OVERDUE' }
        # Grocy due type 2 is a use-by date (food safety), 1 a best-before date (quality).
        if ($product.due_type -eq 2) { $marks += 'USE-BY' }
        if ($batch.open -eq 1) { $marks += 'open' }
        Write-Output ("{0}  {1,8} {2,-8} {3}  [{4}]  {5}" -f $batch.best_before_date, $batch.amount,
            (Get-StockUnitName $product $units $batch.amount), $product.name, $location.name, ($marks -join ', ')).TrimEnd()
    }
}

function Show-Products {
    $units = Get-Objects 'quantity_units'
    (Get-Objects 'products') | Sort-Object name | ForEach-Object {
        Write-Output ("{0,4}  {1} [{2}]" -f $_.id, $_.name, (Get-StockUnitName $_ $units))
    }
}

function Show-ShoppingList {
    $products = Get-Objects 'products'
    $units = Get-Objects 'quantity_units'
    $items = @((Get-Objects 'shopping_list') | Where-Object { $_.done -eq 0 })
    if ($items.Count -eq 0) {
        Write-Output 'The shopping list is empty.'
        return
    }
    foreach ($item in $items) {
        $product = $products | Where-Object { $_.id -eq $item.product_id } | Select-Object -First 1
        $name = if ($product) { $product.name } else { $item.note }
        $unit = if ($product) { Get-StockUnitName $product $units $item.amount } else { '' }
        Write-Output ("{0,8} {1,-8} {2}" -f $item.amount, $unit, $name)
    }
}

switch ($PSCmdlet.ParameterSetName) {
    'Setup' { Invoke-Setup $Setup }
    'Purchase' { Invoke-Booking $Purchase 'purchase' }
    'Inventory' { Invoke-Booking $Inventory 'inventory' }
    'Expiring' { Show-Expiring $Days }
    'Products' { Show-Products }
    'ShoppingList' { Show-ShoppingList }
    default { Show-Stock }
}
