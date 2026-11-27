package com.dailyflow.service

import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionContinueTest {
    @Test fun `the free bypass overlay (no reaction) shows Continue Anyway`() {
        assertTrue(continueVisible(null))
    }

    @Test fun `a loading or loaded GIF hides Continue Anyway`() {
        assertFalse(continueVisible(ReactionUi.Loading))
        assertFalse(continueVisible(ReactionUi.Loaded(ColorDrawable())))
    }

    @Test fun `a failed GIF brings Continue back so the user is never trapped`() {
        assertTrue(continueVisible(ReactionUi.Failed))
    }
}
