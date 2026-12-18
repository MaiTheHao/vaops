package c4f.vannang.vaops.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Module rules for every {@code c4f.vannang.vaops.module.<name>} package. The rules are
 * deliberately module-agnostic: adding a new module automatically opts it in.
 *
 * <p>Expected layout per module:
 *
 * <pre>
 * module/&lt;name&gt;/port            public API (DTOs, API services)
 * module/&lt;name&gt;/internal        domain, use cases, repositories (private)
 * module/&lt;name&gt;/infrastructure  web adapters, persistence adapters
 * </pre>
 */
@AnalyzeClasses(packages = "c4f.vannang.vaops", importOptions = DoNotIncludeTests.class)
class ModuleArchitectureTest {

  private static final String MODULES = "c4f.vannang.vaops.module.";
  private static final String ANY_INTERNAL = MODULES + "*.internal..";
  private static final String ANY_PORT = MODULES + "*.port..";
  private static final String ANY_INFRASTRUCTURE = MODULES + "*.infrastructure..";

  /**
   * 1. Internal must never reach back out to its own module boundary. Dependencies flow inward:
   * port/infrastructure -> internal. Calls to another module's port are still allowed.
   */
  @ArchTest
  static final ArchRule internal_must_not_depend_on_own_port_or_infrastructure =
      classes()
          .that()
          .resideInAPackage(ANY_INTERNAL)
          .should(ModuleBoundaryConditions.notDependOnOwnModuleBoundary());

  /**
   * 1a. Carve-out: an internal mapper may only depend on its own module's outer DTOs when crossing
   * the module boundary.
   */
  @ArchTest
  static final ArchRule internal_mapper_may_only_depend_on_own_outer_dtos =
      classes()
          .that()
          .resideInAPackage(MODULES + "*.internal.mapper..")
          .should(ModuleBoundaryConditions.mapperMayOnlyDependOnOwnOuterDtos())
          .allowEmptyShould(true);

  /** 2. A module's public API must not know about delivery/persistence adapters. */
  @ArchTest
  static final ArchRule port_must_not_depend_on_infrastructure =
      noClasses()
          .that()
          .resideInAPackage(ANY_PORT)
          .should()
          .dependOnClassesThat()
          .resideInAPackage(ANY_INFRASTRUCTURE)
          .allowEmptyShould(true);

  /**
   * 2a. Infrastructure adapters must not depend on their own module's public port; they go through
   * internal use cases instead.
   */
  @ArchTest
  static final ArchRule infrastructure_must_not_depend_on_own_port =
      classes()
          .that()
          .resideInAPackage(ANY_INFRASTRUCTURE)
          .should(ModuleBoundaryConditions.notDependOnOwnModulePort());

  /** 3. Internal is private: only the same module may access it, never core, shared or peers. */
  @ArchTest
  static final ArchRule internal_must_only_be_accessed_within_its_module =
      classes()
          .that()
          .resideInAPackage(ANY_INTERNAL)
          .should(ModuleBoundaryConditions.onlyAccessedWithinOwnModule());

  /**
   * 3a. Infrastructure is private too: classes outside a module must never reach into that module's
   * infrastructure.
   */
  @ArchTest
  static final ArchRule foreign_infrastructure_must_only_be_accessed_within_its_module =
      classes()
          .that()
          .resideInAPackage(ANY_INFRASTRUCTURE)
          .should(ModuleBoundaryConditions.onlyAccessedWithinOwnModule());

  /** 4. Shared building blocks must stay independent of core and every business module. */
  @ArchTest
  static final ArchRule shared_must_not_depend_on_core_or_modules =
      noClasses()
          .that()
          .resideInAPackage("c4f.vannang.vaops.shared..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("c4f.vannang.vaops.core..", "c4f.vannang.vaops.module..");

  /** 5. Cross-cutting core must never depend on any business module. */
  @ArchTest
  static final ArchRule core_must_not_depend_on_modules =
      noClasses()
          .that()
          .resideInAPackage("c4f.vannang.vaops.core..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("c4f.vannang.vaops.module..");

  /** 6. No cycles between modules, nor between the port/internal/infrastructure slices of a module. */
  @ArchTest
  static final ArchRule module_slices_must_be_free_of_cycles =
      slices().matching(MODULES + "(*).(*)..").should().beFreeOfCycles();

  /** 7. No cycles between the top-level module, core, and shared slices. */
  @ArchTest
  static final ArchRule root_slices_must_be_free_of_cycles =
      slices().matching("c4f.vannang.vaops.(*)..").should().beFreeOfCycles();
}
