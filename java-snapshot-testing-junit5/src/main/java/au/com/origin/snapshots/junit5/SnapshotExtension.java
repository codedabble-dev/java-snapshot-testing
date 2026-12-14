package au.com.origin.snapshots.junit5;

import au.com.origin.snapshots.Expect;
import au.com.origin.snapshots.SnapshotVerifier;
import au.com.origin.snapshots.config.PropertyResolvingSnapshotConfig;
import au.com.origin.snapshots.config.SnapshotConfig;
import au.com.origin.snapshots.config.SnapshotConfigInjector;
import au.com.origin.snapshots.exceptions.SnapshotMatchException;
import au.com.origin.snapshots.logging.LoggingHelper;
import au.com.origin.snapshots.utils.ReflectionUtils;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.HashSet;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;

@Slf4j
public class SnapshotExtension
    implements AfterAllCallback,
        BeforeAllCallback,
        SnapshotConfigInjector,
        ParameterResolver,
        BeforeEachCallback {

  private SnapshotVerifier snapshotVerifier;

  @Override
  public void beforeAll(ExtensionContext context) {
    // don't fail if a test is run alone from the IDE for example
    boolean failOnOrphans = shouldFailOnOrphans(context);
    Class<?> testClass =
        context
            .getTestClass()
            .orElseThrow(() -> new SnapshotMatchException("Unable to locate Test class"));
    this.snapshotVerifier = new SnapshotVerifier(getSnapshotConfig(), testClass, failOnOrphans);
  }

  @Override
  public void afterAll(ExtensionContext context) {
    this.snapshotVerifier.validateSnapshots();
  }

  @Override
  public SnapshotConfig getSnapshotConfig() {
    return new PropertyResolvingSnapshotConfig();
  }

  /**
   * FIXME This is a hack until I find the correct way to determine if a test run is individual or
   * as part of a class
   *
   * @param context
   * @return
   */
  private boolean shouldFailOnOrphans(ExtensionContext context) {
    return context
        .getTestClass()
        .map(SnapshotExtension::hasMultipleTestCases)
        .orElse(true);
  }

  static boolean hasMultipleTestCases(Class<?> testClass) {
    Set<String> testMethods = new HashSet<>();
    for (Class<?> current = testClass;
        current != null && current != Object.class;
        current = current.getSuperclass()) {
      for (Method method : current.getDeclaredMethods()) {
        if (isTestMethod(method)) {
          testMethods.add(methodSignature(method));
        }
      }
      for (Class<?> nestedClass : current.getDeclaredClasses()) {
        if (nestedClass.isAnnotationPresent(Nested.class)) {
          testMethods.add(nestedClass.getName());
        }
      }
      for (Class<?> interfaceClass : current.getInterfaces()) {
        addTestMethodsFromInterface(interfaceClass, testMethods);
      }
    }
    return testMethods.size() > 1;
  }

  private static void addTestMethodsFromInterface(
      Class<?> interfaceClass, Set<String> testMethods) {
    for (Method method : interfaceClass.getDeclaredMethods()) {
      if (isTestMethod(method)) {
        testMethods.add(methodSignature(method));
      }
    }
    for (Class<?> superInterface : interfaceClass.getInterfaces()) {
      addTestMethodsFromInterface(superInterface, testMethods);
    }
  }

  private static boolean isTestMethod(Method method) {
    if (Modifier.isStatic(method.getModifiers())) {
      return false;
    }
    return isTestAnnotation(method);
  }

  private static boolean isTestAnnotation(AnnotatedElement element) {
    for (Annotation annotation : element.getAnnotations()) {
      if (isTestAnnotationType(annotation.annotationType(), new HashSet<>())) {
        return true;
      }
    }
    return false;
  }

  private static boolean isTestAnnotationType(
      Class<? extends Annotation> annotationType, Set<Class<? extends Annotation>> visited) {
    if (!visited.add(annotationType)) {
      return false;
    }
    String annotationName = annotationType.getName();
    if (annotationName.equals("org.junit.jupiter.api.Test")
        || annotationName.equals("org.junit.jupiter.api.RepeatedTest")
        || annotationName.equals("org.junit.jupiter.params.ParameterizedTest")
        || annotationName.equals("org.junit.jupiter.api.TestFactory")
        || annotationName.equals("org.junit.jupiter.api.TestTemplate")) {
      return true;
    }
    for (Annotation annotation : annotationType.getAnnotations()) {
      if (isTestAnnotationType(annotation.annotationType(), visited)) {
        return true;
      }
    }
    return false;
  }

  private static String methodSignature(Method method) {
    StringBuilder signature = new StringBuilder(method.getName());
    for (Parameter parameter : method.getParameters()) {
      signature.append('|').append(parameter.getType().getName());
    }
    return signature.toString();
  }

  @Override
  public boolean supportsParameter(
      ParameterContext parameterContext, ExtensionContext extensionContext)
      throws ParameterResolutionException {
    boolean supports = parameterContext.getParameter().getType() == Expect.class;
    if (supports) {
      LoggingHelper.deprecatedV5(
          log,
          "Injecting 'Expect' via method a argument is no longer recommended. Consider using instance variable injection instead.");
    }
    return supports;
  }

  @Override
  public Object resolveParameter(
      ParameterContext parameterContext, ExtensionContext extensionContext)
      throws ParameterResolutionException {
    return new Expect(
        snapshotVerifier,
        extensionContext
            .getTestMethod()
            .orElseThrow(() -> new RuntimeException("getTestMethod() is missing")));
  }

  @Override
  public void beforeEach(ExtensionContext context) {
    if (context.getTestInstance().isPresent() && context.getTestMethod().isPresent()) {
      ReflectionUtils.findFieldByPredicate(
              context.getTestClass().get(), (field) -> field.getType() == Expect.class)
          .ifPresent(
              (field) -> {
                Expect expect = Expect.of(snapshotVerifier, context.getTestMethod().get());
                ReflectionUtils.makeAccessible(field);
                try {
                  field.set(context.getTestInstance().get(), expect);
                } catch (IllegalAccessException e) {
                  throw new RuntimeException(e);
                }
              });
    }
  }
}
