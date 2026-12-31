package com.app.mealflow.core

import com.app.mealflow.core.network.refreshRefused
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPolicyTest {
    @Test fun refusedSessionSignsOut() = listOf(400, 401, 403).forEach { assertTrue(refreshRefused(it)) }

    @Test fun serverTroubleKeepsTheSession() = listOf(408, 429, 500, 502, 503, 504).forEach { assertFalse(refreshRefused(it)) }
}
