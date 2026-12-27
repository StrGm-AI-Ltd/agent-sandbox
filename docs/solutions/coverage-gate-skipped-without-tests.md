---
title: A module without tests skipped JaCoCo's coverage gate
date: 2026-12-26
tags: [build, gradle, jacoco, codecov]
pr: StrGm-AI-Ltd/agent-sandbox#17
---
**Symptoms:** a module with one hand-written class and no tests passed `./gradlew build`. Its
`jacocoTestCoverageVerification` task was `SKIPPED`, and CI chose the empty upload, which posts `codecov/patch` as
passing.

**Root cause:** the gate's task extends Gradle's `JacocoReportBase`, which runs a task only when an execution data
file exists (`onlyIf("Any of the execution data files exists", …)`, line 67 in Gradle 8.14.9). A module without
tests writes no execution data. The first check of the gate planted its class in a module that already had tests, so it
missed the case. The first fix then forced only the gate. The report task extends the same class, so it still skipped
the module, and Codecov never saw the untested class.

**Fix:** one `JacocoReportBase` block in the root `build.gradle` forces the gate and the report alike, with
`setOnlyIf('a module without tests is measured too') { true }`. An untested class then fails the gate at 0.00 of
lines, and the report holds it. `measuredClasses.builtBy(sourceSets.main.output)` declares the compilation that
`./gradlew build -x test` needs. CI fails when a passing build wrote no coverage report. The build also stops on any
Gradle version but 8.14.9, until an upgrade proves the gate again.

**Prevention:** prove a coverage gate with a violation planted in each form that it can take. That means an untested
class in a module with tests, one in a new module without tests, and an empty module. Follow each form through CI as
well as the build: the report it writes decides what Codecov sees. The Gradle version check catches an upgrade that
changes the skip.
