#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
SDK=${YCOMMON_TEST_ROOT:-"$PWD/common-independent"}
test -f "$SDK/common-core/src/main/java/com/yagay/common/sdk/plugin/YProcessHookLease.java" || { echo "Checkout pinned YCommon into common-independent"; exit 1; }
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT HUP INT TERM
# Physical source directories are organized by role; keep Java package identity.
P="$OUT/sources"
mkdir "$P"
find "$PWD/app/src/main/java/com/yagay/ydouyin" -name '*.java' -type f | while IFS= read -r file; do
  ln -s "$file" "$P/$(basename "$file")"
done
javac --release 17 -d "$OUT" "$PWD/common-hook/src/main/java/com/yagay/hook/internal/Api29.java" "$PWD/common-hook/src/main/java/com/yagay/hook/FailureFuse.java" "$PWD/common-hook/src/main/java/com/yagay/hook/RegistrationGate.java" "$PWD/common-hook/src/main/java/com/yagay/hook/CallbackEpoch.java" "$PWD/common-hook/src/main/java/com/yagay/hook/RepairPermit.java" "$PWD/common-hook/src/main/java/com/yagay/hook/ReversibleValue.java" "$PWD/common-hook/src/main/java/com/yagay/hook/BoundedTree.java" "$PWD/common-hook/src/main/java/com/yagay/hook/DeadlineQueue.java" "$PWD/common-hook/src/main/java/com/yagay/hook/ApkInventory.java" "$PWD/common-hook/src/main/java/com/yagay/hook/DiscoveryEvidence.java" "$PWD/common-hook/src/main/java/com/yagay/hook/EvidenceAssessment.java" "$PWD/common-hook/src/main/java/com/yagay/hook/IdentitySlot.java" "$PWD/common-hook/src/main/java/com/yagay/hook/ConfigDelta.java" "$PWD/common-hook/src/main/java/com/yagay/hook/CallbackBoundary.java" "$PWD/common-hook/src/main/java/com/yagay/hook/HookRepairEngine.java" "$PWD/common-hook/src/main/java/com/yagay/hook/VerifiedResolution.java" "$PWD/common-hook/src/main/java/com/yagay/hook/VerifiedGroup.java" "$PWD/common-hook/src/main/java/com/yagay/hook/SharedHookDispatch.java" "$PWD/common-hook/src/main/java/com/yagay/hook/OwnedResources.java" "$PWD/common-hook/src/main/java/com/yagay/hook/CallbackLifetime.java" "$PWD/common-hook/src/main/java/com/yagay/hook/ListenerFanout.java" "$PWD/common-hook/src/main/java/com/yagay/hook/ModuleCallbackGuard.java" "$PWD/common-hook/src/main/java/com/yagay/hook/OwnedDeadlineQueue.java" "$PWD/common-hook/src/main/java/com/yagay/hook/KeyedLeasePool.java" "$PWD/common-hook/src/main/java/com/yagay/hook/NativeInvocationBoundary.java" "$PWD/common-hook/src/main/java/com/yagay/hook/RenderFitMath.java" "$PWD/common-hook/src/main/java/com/yagay/hook/VerifiedRepairTarget.java" "$PWD/common-hook/src/main/java/com/yagay/hook/CommonFeatureDiagnostics.java" tests/VerifiedRepairTargetTest.java tests/NativeInvocationBoundaryTest.java tests/KeyedLeasePoolTest.java tests/RuntimeOwnershipTest.java tests/SharedHookDispatchTest.java tests/VerifiedGroupTest.java tests/VerifiedResolutionTest.java tests/HookRepairEngineTest.java tests/CommonHookSafetyTest.java tests/ApkInventoryTest.java "$P/QualitySelection.java" "$P/ShareLinkCleaner.java" "$P/WebDavTarget.java" "$P/AspectFit.java" "$P/HookFuse.java" "$P/WebDavHistory.java" tests/FeatureSmokeTest.java tests/WebDavTargetTest.java tests/ExtendedRegressionTest.java tests/WebDavHistoryTest.java "$P/SeekScale.java" tests/SeekScaleTest.java "$P/ResumeGuard.java" "$P/RainbowRanges.java" "$P/MotionPhotoFormat.java" "$P/DownloadNames.java" tests/ResumeMotionTest.java
java -cp "$OUT" com.yagay.ydouyin.FeatureSmokeTest
java -cp "$OUT" com.yagay.ydouyin.WebDavTargetTest
java -cp "$OUT" com.yagay.ydouyin.ExtendedRegressionTest
java -cp "$OUT" com.yagay.ydouyin.WebDavHistoryTest

java -cp "$OUT" com.yagay.ydouyin.SeekScaleTest

java -cp "$OUT" com.yagay.ydouyin.ResumeMotionTest

# Public API-shaped test doubles isolate guard behavior; no claim of Android type checking.
javac --release 17 -cp "$OUT" -d "$OUT" tests/stubs/io/github/libxposed/api/XposedInterface.java tests/stubs/com/yagay/ydouyin/HookDiagnostics.java "$P/GuardedHook.java" "$P/VoiceUrlFormat.java" tests/GuardedHookTest.java tests/VoiceUrlFormatTest.java
java -cp "$OUT" com.yagay.ydouyin.GuardedHookTest
java -cp "$OUT" com.yagay.ydouyin.VoiceUrlFormatTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/RuntimeGuard.java" tests/RuntimeGuardTest.java
java -cp "$OUT" com.yagay.ydouyin.RuntimeGuardTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/CacheBudget.java" tests/CacheBudgetTest.java
java -cp "$OUT" com.yagay.ydouyin.CacheBudgetTest
javac --release 17 -cp "$OUT" -d "$OUT" tests/legacy/RepairSlot.java tests/RepairSlotTest.java
java -cp "$OUT" com.yagay.ydouyin.RepairSlotTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/QualityAudit.java" tests/QualityAuditTest.java
java -cp "$OUT" com.yagay.ydouyin.QualityAuditTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/LocalMediaFilter.java" "$P/WatchBudget.java" tests/LocalToolsTest.java
java -cp "$OUT" com.yagay.ydouyin.LocalToolsTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/PlaybackPolicy.java" tests/PlaybackPolicyTest.java
java -cp "$OUT" com.yagay.ydouyin.PlaybackPolicyTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/ToolOrder.java" "$P/SamsungMotionFormat.java" tests/RC2ToolsTest.java
java -cp "$OUT" com.yagay.ydouyin.RC2ToolsTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/MediaFingerprint.java" tests/MediaFingerprintTest.java
java -cp "$OUT" com.yagay.ydouyin.MediaFingerprintTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/HookRegistryCore.java" tests/HookRegistryCoreTest.java "$P/QualityCandidates.java" tests/QualityCandidatesTest.java
java -cp "$OUT" com.yagay.ydouyin.HookRegistryCoreTest
java -cp "$OUT" com.yagay.ydouyin.QualityCandidatesTest
javac --release 17 -cp "$OUT" -d "$OUT" "$SDK/common-core/src/main/java/com/yagay/common/sdk/plugin/YPluginProtocol.java" "$SDK/common-core/src/main/java/com/yagay/common/sdk/plugin/YProcessHookLease.java" "$P/HookDispatch.java" "$P/PhysicalHooks.java" tests/PhysicalHooksTest.java
java -cp "$OUT" com.yagay.ydouyin.PhysicalHooksTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/AwemeAdapter.java" tests/ConsolidationTest.java
java -cp "$OUT" com.yagay.ydouyin.ConsolidationTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/GestureControl.java" "$P/FeedPageLedger.java" "$P/MediaJob.java" tests/MigrationNextTest.java
java -cp "$OUT" com.yagay.ydouyin.MigrationNextTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/LocalMediaRequest.java" tests/CompletionMigrationTest.java
java -cp "$OUT" com.yagay.ydouyin.CompletionMigrationTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/AnalyzerTrace.java" "$P/AnalyzerProbes.java" tests/AnalyzerTraceTest.java
java -cp "$OUT" com.yagay.ydouyin.AnalyzerTraceTest

# Verify the complete production settings schema independently of the Activity.
javac --release 17 -cp "$OUT" -d "$OUT" tests/stubs/android/content/SharedPreferences.java tests/stubs/com/google/re2j/Pattern.java tests/stubs/com/google/re2j/PatternSyntaxException.java "$P/SettingsCatalog.java" "$P/SettingsRegistry.java" "$P/SettingsFields.java" "$P/SettingsMetadata.java" "$P/FeedRules.java" "$P/HomeTabRules.java" "$P/DynamicCleanupRules.java" "$P/Options.java" "$P/MetadataFilter.java" tests/SettingsCatalogTest.java
java -cp "$OUT" com.yagay.ydouyin.SettingsCatalogTest
javac --release 17 -cp "$OUT" -d "$OUT" "$P/DynamicCleanupCodec.java" tests/DynamicCleanupSmokeTest.java
java -cp "$OUT" com.yagay.ydouyin.DynamicCleanupSmokeTest

java -cp "$OUT" com.yagay.ydouyin.CommonHookSafetyTest
java -cp "$OUT" com.yagay.hook.HookRepairEngineTest
java -cp "$OUT" com.yagay.hook.VerifiedResolutionTest
java -cp "$OUT" com.yagay.hook.VerifiedGroupTest
java -cp "$OUT" com.yagay.hook.SharedHookDispatchTest
java -cp "$OUT" com.yagay.hook.RuntimeOwnershipTest
java -cp "$OUT" com.yagay.hook.KeyedLeasePoolTest
java -cp "$OUT" com.yagay.hook.NativeInvocationBoundaryTest
java -cp "$OUT" com.yagay.hook.VerifiedRepairTargetTest
