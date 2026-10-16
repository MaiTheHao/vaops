package c4f.vannang.vaops.architecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "c4f.vannang.vaops", importOptions = DoNotIncludeTests.class)
class ModuleEncapsulationTest {

        private static final String M = "c4f.vannang.vaops.modules.";

        @ArchTest
        static final ArchRule no_foreign_identity_internal = noClasses().that().resideOutsideOfPackage(M + "identity..")
                        .should().dependOnClassesThat().resideInAPackage(M + "identity.internal..");

        @ArchTest
        static final ArchRule no_foreign_authorization_internal = noClasses().that()
                        .resideOutsideOfPackage(M + "authorization..")
                        .should().dependOnClassesThat().resideInAPackage(M + "authorization.internal..");

        @ArchTest
        static final ArchRule no_foreign_authentication_internal = noClasses().that()
                        .resideOutsideOfPackage(M + "authentication..")
                        .should().dependOnClassesThat().resideInAPackage(M + "authentication.internal..");
}
