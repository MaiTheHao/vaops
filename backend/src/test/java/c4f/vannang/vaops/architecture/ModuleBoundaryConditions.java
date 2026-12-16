package c4f.vannang.vaops.architecture;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * Module-agnostic conditions for the {@code modules.<name>.<layer>} layout. They work for every
 * module under {@code c4f.vannang.vaops.modules}, not just the current IAM module.
 *
 * <p>Uses direct type dependencies (fields, parameters, return types, generic arguments, ...) and
 * not only bytecode accesses, so a field/parameter referencing a forbidden package is caught too.
 */
final class ModuleBoundaryConditions {

  private static final String MODULES_PREFIX = "c4f.vannang.vaops.modules.";

  private ModuleBoundaryConditions() {}

  /**
   * A class in {@code modules.<name>.internal} must not depend on its own module's {@code port} or
   * {@code infrastructure}, except that classes in {@code internal.mapper} may depend on their own
   * module's outer DTOs ({@code port..dto..} and {@code infrastructure..dto..}). Cross-module
   * dependencies on another module's port are allowed.
   */
  static ArchCondition<JavaClass> notDependOnOwnModuleBoundary() {
    return new ArchCondition<>("not depend on its own module's port or infrastructure") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        String module = moduleName(item.getPackageName());
        if (module == null) {
          return;
        }
        for (Dependency dependency : item.getDirectDependenciesFromSelf()) {
          JavaClass target = dependency.getTargetClass();
          if (!module.equals(moduleName(target.getPackageName()))) {
            continue;
          }
          String targetLayer = layerName(target.getPackageName());
          if (!"port".equals(targetLayer) && !"infrastructure".equals(targetLayer)) {
            continue;
          }
          if (isInternalMapper(item) && isOwnOuterDto(module, target.getPackageName())) {
            continue;
          }
          events.add(
              SimpleConditionEvent.violated(
                  item,
                  item.getName()
                      + " depends on its own module's "
                      + targetLayer
                      + " class "
                      + target.getName()
                      + " ("
                      + dependency.getDescription()
                      + ")"));
        }
      }
    };
  }

  /**
   * A class in {@code modules.<name>.internal.mapper} may only cross its module boundary to depend
   * on its own module's outer DTOs ({@code port..dto..} / {@code infrastructure..dto..}).
   */
  static ArchCondition<JavaClass> mapperMayOnlyDependOnOwnOuterDtos() {
    return new ArchCondition<>("only depend on its own module's outer DTOs") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        String module = moduleName(item.getPackageName());
        if (module == null) {
          return;
        }
        for (Dependency dependency : item.getDirectDependenciesFromSelf()) {
          JavaClass target = dependency.getTargetClass();
          String targetPackage = target.getPackageName();
          String targetLayer = layerName(targetPackage);
          if (!"port".equals(targetLayer) && !"infrastructure".equals(targetLayer)) {
            continue;
          }
          if (module.equals(moduleName(targetPackage))
              && isOwnOuterDto(module, targetPackage)) {
            continue;
          }
          events.add(
              SimpleConditionEvent.violated(
                  item,
                  item.getName()
                      + " depends on non-own outer DTO class "
                      + target.getName()
                      + " ("
                      + dependency.getDescription()
                      + ")"));
        }
      }
    };
  }

  /** A class in {@code modules.<name>.infrastructure} must not depend on its own module port. */
  static ArchCondition<JavaClass> notDependOnOwnModulePort() {
    return new ArchCondition<>("not depend on its own module's port") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        String module = moduleName(item.getPackageName());
        if (module == null) {
          return;
        }
        for (Dependency dependency : item.getDirectDependenciesFromSelf()) {
          JavaClass target = dependency.getTargetClass();
          if (!module.equals(moduleName(target.getPackageName()))) {
            continue;
          }
          if ("port".equals(layerName(target.getPackageName()))) {
            events.add(
                SimpleConditionEvent.violated(
                    item,
                    item.getName()
                        + " depends on its own module's port class "
                        + target.getName()
                        + " ("
                        + dependency.getDescription()
                        + ")"));
          }
        }
      }
    };
  }

  /**
   * Classes in {@code modules.<name>.internal} or {@code modules.<name>.infrastructure} are private
   * to that module: any dependency coming from another module (or from core/shared) is a boundary
   * violation.
   */
  static ArchCondition<JavaClass> onlyAccessedWithinOwnModule() {
    return new ArchCondition<>("only be accessed from within its own module") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        String module = moduleName(item.getPackageName());
        if (module == null) {
          return;
        }
        for (Dependency dependency : item.getDirectDependenciesToSelf()) {
          JavaClass origin = dependency.getOriginClass();
          if (!module.equals(moduleName(origin.getPackageName()))) {
            events.add(
                SimpleConditionEvent.violated(
                    item,
                    origin.getName()
                        + " outside module '"
                        + module
                        + "' depends on class "
                        + item.getName()
                        + " ("
                        + dependency.getDescription()
                        + ")"));
          }
        }
      }
    };
  }

  private static boolean isInternalMapper(JavaClass item) {
    return item.getPackageName().contains(".internal.mapper");
  }

  private static boolean isOwnOuterDto(String module, String packageName) {
    if (!module.equals(moduleName(packageName))) {
      return false;
    }
    String targetLayer = layerName(packageName);
    if (!"port".equals(targetLayer) && !"infrastructure".equals(targetLayer)) {
      return false;
    }
    return ("." + packageName + ".").contains(".dto.");
  }

  /** Returns the module segment of {@code modules.<name>...}, or {@code null} if not in a module. */
  private static String moduleName(String packageName) {
    if (packageName == null || !packageName.startsWith(MODULES_PREFIX)) {
      return null;
    }
    String remainder = packageName.substring(MODULES_PREFIX.length());
    int separator = remainder.indexOf('.');
    return separator < 0 ? remainder : remainder.substring(0, separator);
  }

  /** Returns {@code port}, {@code internal}, {@code infrastructure}, or {@code null}. */
  private static String layerName(String packageName) {
    if (packageName == null || !packageName.startsWith(MODULES_PREFIX)) {
      return null;
    }
    String remainder = packageName.substring(MODULES_PREFIX.length());
    int moduleSeparator = remainder.indexOf('.');
    if (moduleSeparator < 0) {
      return null;
    }
    String afterModule = remainder.substring(moduleSeparator + 1);
    int layerSeparator = afterModule.indexOf('.');
    return layerSeparator < 0 ? afterModule : afterModule.substring(0, layerSeparator);
  }
}
