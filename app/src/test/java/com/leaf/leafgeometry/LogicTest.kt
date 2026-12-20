package com.leaf.leafgeometry
import org.junit.Assert.*
import org.junit.Test
class LogicTest {
    @Test fun catalogue() {
        assertEquals(42, SHAPES.size)
        assertEquals(SHAPES.size, SHAPES.map { it.id }.distinct().size)
        assertEquals(12, THEOREMS.size)
        assertEquals(THEOREMS.size, THEOREMS.map { it.id }.distinct().size)
        assertTrue(SHAPES.all { it.fields.isNotEmpty() && it.formula.isNotBlank() })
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
    @Test fun nouveauxCalculs() {
        assertTrue(geometryCalc("cote_manquant", listOf(5.0, 3.0)).any { it.contains("4") })
        assertTrue(geometryCalc("angle_manquant", listOf(90.0, 30.0)).any { it.contains("60") })
        assertTrue(geometryCalc("rayon_aire", listOf(Math.PI)).first().contains("1"))
        assertTrue(geometryCalc("rayon_circ", listOf(2 * Math.PI)).first().contains("1"))
        assertTrue(geometryCalc("cote_carre", listOf(25.0, 0.0)).any { it.contains("5") })
        assertTrue(geometryCalc("aire_coord", listOf(0.0, 0.0, 4.0, 0.0, 0.0, 3.0)).any { it.contains("6") })
        assertTrue(geometryCalc("barycentre", listOf(0.0, 0.0, 3.0, 0.0, 0.0, 3.0)).first().contains("1"))
        assertTrue(geometryCalc("equilateral", listOf(2.0)).any { it.contains("6") })
        assertTrue(geometryCalc("tube", listOf(2.0, 1.0, 1.0)).any { it.contains("9,424") })
        assertTrue(geometryCalc("isocele", listOf(6.0, 5.0)).any { it.contains("12") })
        assertTrue(geometryCalc("demicercle", listOf(1.0)).first().contains("1,570"))
        assertTrue(geometryCalc("cote_manquant", listOf(3.0, 5.0)).first().startsWith("⚠"))
    }
    @Test fun rechercheSansAccents() {
        assertTrue(matchesQuery("Géométrie du cercle", "geometrie"))
    }
}
