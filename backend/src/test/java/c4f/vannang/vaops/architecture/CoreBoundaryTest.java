package c4f.vannang.vaops.architecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "c4f.vannang.vaops", importOptions = DoNotIncludeTests.class)
class CoreBoundaryTest {

    private static final String M = "c4f.vannang.vaops.modules.";

    @ArchTest
    static final ArchRule core_no_authn_authz_dependency = noClasses().that().resideInAPackage("c4f.vannang.vaops.core..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(M + "authentication..", M + "authorization..");
}
