package de.tiktak.cookbook;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import org.springframework.data.repository.Repository;

@AnalyzeClasses(packages = "de.tiktak.cookbook", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersUseServicesNotRepositories = noClasses()
            .that().resideInAnyPackage("..api..", "..web..")
            .should().dependOnClassesThat().areAssignableTo(Repository.class);

    @ArchTest
    static final ArchRule domainDoesNotKnowTheDeliveryLayer = noClasses()
            .that().resideInAnyPackage("de.tiktak.cookbook.recipe", "de.tiktak.cookbook.mealplan",
                    "de.tiktak.cookbook.note", "de.tiktak.cookbook.category", "de.tiktak.cookbook.importing",
                    "de.tiktak.cookbook.pantry")
            .should().dependOnClassesThat().resideInAnyPackage("de.tiktak.cookbook..api..", "de.tiktak.cookbook..web..");
}
