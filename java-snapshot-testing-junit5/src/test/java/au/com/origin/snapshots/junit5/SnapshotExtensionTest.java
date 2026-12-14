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
}
