package com.leaf.leafgeometry
import org.junit.Assert.*
import org.junit.Test
class LogicTest {
    @Test fun catalogue() {
        assertEquals(28, SHAPES.size)
        assertEquals(SHAPES.size, SHAPES.map { it.id }.distinct().size)
    }
    @Test fun calculsConnus() {
        assertTrue(geometryCalc("carre", listOf(5.0)).any { it.contains("25") })
        assertTrue(geometryCalc("rectangle", listOf(5.0, 3.0)).any { it.contains("15") })
        assertTrue(geometryCalc("pythagore", listOf(3.0, 4.0)).any { it.contains("5") })
        assertTrue(geometryCalc("cercle", listOf(1.0)).any { it.contains("3,14159") })
        assertTrue(geometryCalc("triangle3", listOf(1.0, 2.0, 10.0)).first().startsWith("⚠"))
        assertTrue(geometryCalc("cube", listOf(2.0)).any { it.contains("8") })
        assertTrue(geometryCalc("distance", listOf(0.0, 0.0, 3.0, 4.0)).any { it.contains("5") })
    }
}
