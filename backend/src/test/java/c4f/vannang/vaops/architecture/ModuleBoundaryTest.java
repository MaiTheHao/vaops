package c4f.vannang.vaops.architecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "c4f.vannang.vaops", importOptions = DoNotIncludeTests.class)
class ModuleBoundaryTest {

	private static final String M = "c4f.vannang.vaops.modules.";

	@ArchTest
	static final ArchRule identity_is_leaf = noClasses().that().resideInAPackage(M + "identity..")
			.should().dependOnClassesThat()
			.resideInAnyPackage(M + "authorization..", M + "authentication..");

	@ArchTest
	static final ArchRule authorization_is_leaf = noClasses().that().resideInAPackage(M + "authorization..")
			.should().dependOnClassesThat()
			.resideInAnyPackage(M + "identity..", M + "authentication..");
}
