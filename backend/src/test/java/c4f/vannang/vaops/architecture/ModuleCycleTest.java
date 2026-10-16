package c4f.vannang.vaops.architecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "c4f.vannang.vaops", importOptions = DoNotIncludeTests.class)
class ModuleCycleTest {

    private static final String M = "c4f.vannang.vaops.modules.";

    @ArchTest
    static final ArchRule no_cycles = slices().matching(M + "(*)..").should().beFreeOfCycles();
}
