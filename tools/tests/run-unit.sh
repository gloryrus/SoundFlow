#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8 LANG=C.UTF-8
cd "$(dirname "$0")/../.."
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
javac -d "$OUT" app/src/main/java/com/farika/soundflow/{L10n,TrackSwipe,AccountBrowserProfile,AuthCapture,StreamPolicy,RecommendationRanker,AccountScript,ChallengeScript,EqKernel,FocusIntent,ApiRefusal,RestartPolicy,OriginalTransfer,AutoDownloadGate}.java tools/tests/{TrackSwipeTest,AccountBrowserProfileTest,AuthCaptureTest,StreamPolicyTest,RecommendationRankerTest,EqKernelTest,FocusIntentTest,ApiRefusalTest,RestartPolicyTest,OriginalTransferTest,AutoDownloadGateTest}.java tools/tests/account/ExportAccount.java
for test in AuthCaptureTest StreamPolicyTest RecommendationRankerTest EqKernelTest; do java -cp "$OUT" "$test"; done
java -cp "$OUT" com.farika.soundflow.FocusIntentTest
java -cp "$OUT" ApiRefusalTest
java -cp "$OUT" com.farika.soundflow.RestartPolicyTest
java -cp "$OUT" ExportAccount "$OUT"
node tools/tests/account/account-tests.js "$OUT"

node tools/tests/account/challenge-tests.js "$OUT"

java -cp "$OUT" com.farika.soundflow.OriginalTransferTest
java -cp "$OUT" com.farika.soundflow.AutoDownloadGateTest

java -cp "$OUT" com.farika.soundflow.AccountBrowserProfileTest

java -cp "$OUT" com.farika.soundflow.TrackSwipeTest
