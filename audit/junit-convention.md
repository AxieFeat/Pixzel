# Restore the existing JUnit convention

The first real stock `check` failed because `pixzel-test:compileTestKotlin` could not resolve JUnit.
The test library, independent samples and common runtime all contain existing JUnit tests. These
three modules now opt into the existing `pixzel.testing` convention, which provides JUnit API in
testImplementation and the engine/launcher in testRuntimeOnly. No production/API dependency is
added; no tests or Detekt findings are skipped. The other existing module conventions are unchanged.
