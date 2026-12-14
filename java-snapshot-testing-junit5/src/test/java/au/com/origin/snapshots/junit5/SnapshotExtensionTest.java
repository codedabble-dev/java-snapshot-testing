package au.com.origin.snapshots.junit5;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SnapshotExtensionTest {

  @Test
  void detectsMultipleTestMethodsWithoutJunitInternals() {
    assertThat(SnapshotExtension.hasMultipleTestCases(MultipleTestMethods.class)).isTrue();
  }

  @Test
  void detectsSingleTestMethodWithoutJunitInternals() {
    assertThat(SnapshotExtension.hasMultipleTestCases(SingleTestMethod.class)).isFalse();
  }

  @Test
  void detectsInheritedTestMethodsWithoutJunitInternals() {
    assertThat(SnapshotExtension.hasMultipleTestCases(TestClassWithInheritedMethod.class))
        .isTrue();
  }

  @Test
  void detectsMultipleTestMethodsWhenAllAreInherited() {
    assertThat(SnapshotExtension.hasMultipleTestCases(TestClassWithOnlyInheritedMethods.class))
        .isTrue();
  }

  static class MultipleTestMethods {
    @Test
    void first() {}

    @Test
    void second() {}
  }

  static class SingleTestMethod {
    @Test
    void only() {}
  }

  static class TestClassWithInheritedMethod extends TestClassWithBaseMethod {
    @Test
    void declaredTest() {}
  }

  static class TestClassWithBaseMethod {
    @Test
    void inheritedTest() {}

    @Test
    void anotherInheritedTest() {}
  }

  static class TestClassWithOnlyInheritedMethods extends TestClassWithBaseMethod {}
}
