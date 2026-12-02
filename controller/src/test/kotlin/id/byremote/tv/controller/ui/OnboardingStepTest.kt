package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingStepTest {
    @Test fun threeStepPathNumbersEveryScreen() {
        for (k in listOf(TvKind.GOOGLE_TV, TvKind.UNKNOWN)) {
            assertEquals(1 to 3, OnboardingModel.stepOf(k, OnboardingStep.KIND))
            assertEquals(2 to 3, OnboardingModel.stepOf(k, OnboardingStep.DISCOVERY))
            assertEquals(3 to 3, OnboardingModel.stepOf(k, OnboardingStep.PAIRING))
            assertEquals(3 to 3, OnboardingModel.stepOf(k, OnboardingStep.IR_WIZARD)) // "Pakai IR" dari penemuan
            assertEquals(3 to 3, OnboardingModel.stepOf(k, OnboardingStep.BLUETOOTH_GUIDE))
        }
    }

    @Test fun twoStepPathEndsAtTheChosenChannelScreen() {
        for (k in listOf(TvKind.SAMSUNG_LG, TvKind.NON_SMART, TvKind.BLUETOOTH)) {
            assertEquals(1 to 2, OnboardingModel.stepOf(k, OnboardingStep.KIND))
            assertEquals(2 to 2, OnboardingModel.stepOf(k, OnboardingStep.IR_WIZARD))
            assertEquals(2 to 2, OnboardingModel.stepOf(k, OnboardingStep.BLUETOOTH_GUIDE))
        }
    }

    @Test fun totalNeverShrinksBelowTheCurrentStep() {
        for (k in TvKind.entries) for (s in listOf(OnboardingStep.KIND, OnboardingStep.DISCOVERY, OnboardingStep.PAIRING, OnboardingStep.IR_WIZARD, OnboardingStep.BLUETOOTH_GUIDE)) {
            val (n, total) = OnboardingModel.stepOf(k, s); assert(n in 1..total) { "$k $s $n/$total" }
        }
    }
}
