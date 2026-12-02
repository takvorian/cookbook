<#
.SYNOPSIS
    Sends recipes or a weekly meal plan to the Cookbook REST API.

.DESCRIPTION
    Server URL and API key come from git config (once per machine):
        git config --global cookbook.url    http://<server>:8081
        git config --global cookbook.apikey <key>
    Kept ASCII-only and compatible with Windows PowerShell 5.1.

.EXAMPLE
    .\cookbook.ps1 -Recipe recipe.json
    .\cookbook.ps1 -MealPlan quelle\wochenplan-rezepte.json
    .\cookbook.ps1 -ShoppingList 2026-11-28   # fills the Grocy shopping list for that week's plan
#>
[CmdletBinding(DefaultParameterSetName = 'Recipe')]
param(
    [Parameter(Mandatory, ParameterSetName = 'Recipe')]
    [Alias('Rezept')]
    [string] $Recipe,

    [Parameter(Mandatory, ParameterSetName = 'MealPlan')]
    [Alias('Wochenplan')]
    [string] $MealPlan,

    [Parameter(Mandatory, ParameterSetName = 'ShoppingList')]
    [Alias('Einkaufsliste')]
    [string] $ShoppingList
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Get-CookbookSetting([string] $Name) {
    $value = git config --global --get "cookbook.$Name"
    if (-not $value) {
        throw "Missing setting: git config --global cookbook.$Name <value>"
    }
    return $value.Trim()
}

function Read-JsonFile([string] $Path) {
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "File not found: $Path"
    }
    # Read as UTF-8 explicitly; PowerShell 5.1 would otherwise assume the ANSI code page.
    return [System.IO.File]::ReadAllText((Resolve-Path -LiteralPath $Path), [System.Text.Encoding]::UTF8)
}

function Invoke-Cookbook([string] $Method, [string] $Path, [string] $Body) {
    $baseUrl = (Get-CookbookSetting 'url').TrimEnd('/')
    $headers = @{ 'X-Api-Key' = (Get-CookbookSetting 'apikey'); 'Accept-Language' = 'de' }
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($Body)
    $response = Invoke-WebRequest -UseBasicParsing -Method $Method -Uri "$baseUrl/api/v1$Path" -Headers $headers `
        -ContentType 'application/json; charset=utf-8' -Body $bytes
    # Decode as UTF-8 explicitly; PowerShell 5.1 assumes ISO-8859-1 when the content type has no charset.
    return [System.Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray()) | ConvertFrom-Json
}

function Send-Recipe([string] $Path) {
    $result = Invoke-Cookbook 'Post' '/recipes' (Read-JsonFile $Path)
    Write-Output ("Recipe saved: {0} (id {1})" -f $result.title, $result.id)
}

function Send-MealPlan([string] $Path) {
    $json = Read-JsonFile $Path
    $weekStart = ($json | ConvertFrom-Json).weekStart
    if (-not $weekStart) {
        throw "weekStart is missing in $Path"
    }
    $result = Invoke-Cookbook 'Put' "/meal-plans/$weekStart" $json
    Write-Output ("Meal plan {0} to {1} saved with {2} meals" -f $result.weekStart, $result.weekEnd, @($result.entries).Count)
}

function Request-ShoppingList([string] $WeekStart) {
    $result = Invoke-Cookbook 'Post' "/meal-plans/$WeekStart/shopping-list" ''
    if (@($result.added).Count -eq 0) {
        Write-Output 'Nothing to buy: stock and shopping list already cover the plan.'
    }
    foreach ($booking in @($result.added)) {
        Write-Output ("+ {0} {1} {2}" -f $booking.amount, $booking.unit, $booking.productName)
    }
    if (@($result.unmapped).Count -gt 0) {
        Write-Output ("Not linked to Grocy (check by hand): {0}" -f (@($result.unmapped) -join ', '))
    }
    if (@($result.unconvertible).Count -gt 0) {
        Write-Output ("Unit not convertible: {0}" -f (@($result.unconvertible) -join ', '))
    }
}

if ($PSCmdlet.ParameterSetName -eq 'ShoppingList') {
    Request-ShoppingList $ShoppingList
} elseif ($PSCmdlet.ParameterSetName -eq 'MealPlan') {
    Send-MealPlan $MealPlan
} else {
    Send-Recipe $Recipe
}
