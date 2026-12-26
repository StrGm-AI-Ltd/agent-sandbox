---
title: A module without tests skipped JaCoCo's coverage gate
date: 2026-12-26
tags: [build, gradle, jacoco, codecov]
pr: StrGm-AI-Ltd/agent-sandbox#16
---
**Symptoms:** a module with one hand-written class and no tests passed `./gradlew build`. Its
`jacocoTestCoverageVerification` task was `SKIPPED`, and CI chose the empty upload, which posts `codecov/patch` as
passing.

**Root cause:** the gate's task extends Gradle's `JacocoReportBase`, which runs a task only when an execution data
file exists (`onlyIf("Any of the execution data files exists", …)`, line 67 in Gradle 8.14.9). A module without
tests writes no execution data. The first check of the gate planted its class in a module that already had tests, so it
missed the case.

**Fix:** the gate's block in the root `build.gradle` calls
`setOnlyIf('the gate runs for a module without tests') { true }`. An untested class then fails the gate at 0.00 of
lines. CI also fails when a passing build wrote no coverage report.

**Prevention:** prove a coverage gate with a violation planted in each form that it can take. That means an untested
class in a module with tests, and one in a new module without tests.
