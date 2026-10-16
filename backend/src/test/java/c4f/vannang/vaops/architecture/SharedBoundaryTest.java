package c4f.vannang.vaops.architecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "c4f.vannang.vaops", importOptions = DoNotIncludeTests.class)
class SharedBoundaryTest {

    @ArchTest
    static final ArchRule shared_no_module_dependency = noClasses().that()
            .resideInAPackage("c4f.vannang.vaops.shared..")
            .should().dependOnClassesThat().resideInAPackage("c4f.vannang.vaops.modules..");
}
