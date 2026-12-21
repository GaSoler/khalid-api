package com.khalid.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.khalid");
    }

    @Test
    void controllerShouldNotDependOnRepository() {
        noClasses().that().resideInAPackage("..controller..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .allowEmptyShould(true)
                .because("Controllers should not depend on Repositories directly. Use Services instead.")
                .check(classes);
    }

    @Test
    void domainShouldNotDependOnWeb() {
        noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework.web..",
                        "jakarta.servlet..",
                        "..controller..")
                .allowEmptyShould(true)
                .because("Domain classes should not depend on Web classes.")
                .check(classes);
    }

    @Test
    void noCiclesBetweenPackages() {
        slices().matching("com.khalid.(*)..")
                .should().beFreeOfCycles()
                .allowEmptyShould(true)
                .because("There should be no cyclic dependencies between packages.")
                .check(classes);
    }

    @Test
    void noDomainImportConfig() {
        noClasses().that().resideInAPackage("com.khalid.config..")
                .should().dependOnClassesThat().resideInAPackage("com.khalid.config..")
                .allowEmptyShould(true)
                .because("Domain classes should not depend on Config classes.")
                .check(classes);
    }

    @Test
    void jdbcClientJustInRepository() {
        noClasses().that().haveSimpleNameNotEndingWith("Queries")
                .should().dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.jdbc.core.simple.JdbcClient")
                .allowEmptyShould(true)
                .because("JDBC clients should only be used in Repository classes.")
                .check(classes);
    }

}
