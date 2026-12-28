package net.einself.presswerk;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaPackage;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.jmolecules.archunit.JMoleculesArchitectureRules;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureTest {

    private static final String BASE_PACKAGE = "net.einself.presswerk";
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    @Test
    void followsHexagonalArchitecture() {
        // Arrange
        ArchRule rule = JMoleculesArchitectureRules.ensureHexagonal();

        // Act & Assert
        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void applicationDoesNotDependOnAdaptersOrInfrastructure() {
        // Arrange
        ArchRule rule = noClasses().that().resideInAPackage(BASE_PACKAGE + "..application..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(BASE_PACKAGE + "..adapter..", BASE_PACKAGE + "..infrastructure..");

        // Act & Assert
        rule.check(PRODUCTION_CLASSES);
    }

    @Test
    void featureModulesHaveTheRequiredDirectSubpackages() {
        // Arrange
        Set<JavaPackage> topLevelPackages = PRODUCTION_CLASSES.getPackage(BASE_PACKAGE).getSubpackages();
        Set<String> exemptPackages = Set.of("shared", "infrastructure");

        // Act
        List<JavaPackage> featureModules = topLevelPackages.stream()
                .filter(module -> !exemptPackages.contains(module.getRelativeName()))
                .toList();

        // Assert
        assertThat(featureModules).extracting(JavaPackage::getRelativeName).contains("preorder", "settings");
        assertThat(featureModules).allSatisfy(module ->
                assertThat(module.getSubpackages())
                        .as("Direct subpackages of %s", module.getName())
                        .extracting(JavaPackage::getRelativeName)
                        .contains("adapter", "application", "configuration"));
    }
}
