# W8 review: app lock re-prompt loop fix

| Field | Value |
|---|---|
| PR | #91, AppLockGate resume effect keyed on the setting only |
| Head reviewed | `d256aa8` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-20 |
| Verdict | **Pass**. One follow-up (F1) for a separate PR. |

## The fix: pass

**Cause.** The old effect was keyed on `unlocked`. When a prompt passed, `unlocked` changed and the effect was disposed. Its `onPauseOrDispose` ran on that disposal, which was not a configuration change, and set `unlocked = false` again. That started the loop.

**Change.** Keying on `lockEnabled` alone means a successful unlock no longer disposes the effect. The effect body reads `unlocked` through its state delegate, so it always sees the current value.

**Behavior after the fix:**

- **Leaving the app.** On pause without a configuration change, `unlocked` becomes false. On the next resume the prompt is shown. The test `leaving the app locks it again` covers this.
- **Fold or rotation.** `isChangingConfigurations()` is true, so the app stays unlocked. Covered by a test.
- **Failed or cancelled prompt.** It stays locked and prompts once, with no loop. Covered by a test.
- **Recents.** `setRecentsScreenshotEnabled(!lockEnabled)` from L1 is on `main`, so the Recents snapshot stays hidden while the lock is on.
- **Turning the lock on or off.** Toggling the setting re-keys the effect. Turning the lock on while the app is open prompts immediately. Turning it off disposes the old effect and clears `unlocked`, which is harmless because the lock is now off.

## F1 (follow-up, high priority): a lockout path through `prompting`

`prompting` is a `rememberSaveable` value, and `request()` does nothing while it is true. Suppose the activity is recreated while the system prompt is showing:

- a fold or unfold during the prompt, which is likely on this phone; or
- the process being killed and the activity restored.

The old `BiometricPrompt` callback belongs to the destroyed activity. Its result never reaches the new composition, but the restored `prompting` is still true. The owner is left on the lock screen with an Unlock button that does nothing. That breaks the design's own rule that the lock "never locks the owner out". It is not a data leak, and it predates this PR.

Fix it in a separate small PR:

- Make `prompting` plain `remember`, so it resets on recreation.
- Or clear `prompting` on dispose, and let the Unlock button always start a new prompt.

Add a Robolectric test that recreates the activity while a prompt is pending and checks that Unlock prompts again.

## Verdict

**Pass.** Merge on green CI. F1 is the next W6 task.
