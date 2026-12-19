package dev.baker272.vitals.feature.onboarding

/** What the onboarding gate is showing. [Done] means the rest of the app is shown instead. */
sealed interface OnboardingUiState {
    /** Checking Health Connect and the saved flag. Shows nothing, so Today does not flash. */
    data object Checking : OnboardingUiState

    /** Health Connect needs an update before Vitals can read from it. */
    data object UpdateRequired : OnboardingUiState

    /** Health Connect does not exist on this phone. */
    data object Unavailable : OnboardingUiState

    /** First run: explain what is read, then ask for permissions. */
    data object Welcome : OnboardingUiState

    /** Onboarding finished, whatever was granted. */
    data object Done : OnboardingUiState
}
