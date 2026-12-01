package com.pavloglez.xcan.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class MotionPhysicsTest {

    @Test
    fun `appleSpring computes expected harmonic stiffness from response seconds`() {
        val spec = appleSpring<Float>(dampingRatio = 0.8f, responseSec = 0.4f)
        val expectedStiffness = ((2.0 * PI / 0.4) * (2.0 * PI / 0.4)).toFloat()

        assertEquals(0.8f, spec.dampingRatio, 0.001f)
        assertEquals(expectedStiffness, spec.stiffness, 0.05f)
    }

    @Test
    fun `projectMomentum returns zero at rest and scales symmetrically with velocity`() {
        assertEquals(0f, XCanPhysics.projectMomentum(0f), 0.001f)

        val pos = XCanPhysics.projectMomentum(1000f, decelerationRate = 0.99f)
        val neg = XCanPhysics.projectMomentum(-1000f, decelerationRate = 0.99f)

        assertTrue(pos > 90f)
        assertEquals(-pos, neg, 0.001f)
    }

    @Test
    fun `rubberBand resists progressively and never exceeds asymptote`() {
        val dimension = 300f
        val small = XCanPhysics.rubberBand(overshoot = 30f, dimension = dimension, constant = 0.55f)
        val large = XCanPhysics.rubberBand(overshoot = 600f, dimension = dimension, constant = 0.55f)
        val neg = XCanPhysics.rubberBand(overshoot = -30f, dimension = dimension, constant = 0.55f)

        assertTrue(small > 0f)
        assertTrue(large > small)
        assertTrue(large < dimension * 0.55f)
        assertEquals(-small, neg, 0.001f)
        assertEquals(0f, XCanPhysics.rubberBand(50f, dimension = 0f), 0.001f)
    }
}
