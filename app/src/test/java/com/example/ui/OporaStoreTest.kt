package com.example.ui

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OporaStoreTest {
    @Test fun progressSurvivesReopenBreakRevisitAndEdits() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("opora-test", Context.MODE_PRIVATE)
        val course = RuntimeEnvironment.getApplication().assets.open("opora-course.tsv")
            .bufferedReader().useLines(::readOporaCourse)
        val ids = course.map { it.id }
        assertEquals(56, ids.distinct().size)
        var store = OporaStore(prefs, course)
        store.open(ids[0])
        store.markTried(ids[0])
        store.toggleFavorite(ids[1])
        store.saveNote(ids[1], "repeat")
        store.open(ids[2])
        store = OporaStore(prefs, course) // reopen break mid-week
        assertEquals(ids[2], store.currentId)
        assertEquals(setOf(ids[0]), store.tried)
        assertEquals(setOf(ids[1]), store.favorites)
        assertEquals("repeat", store.notes[ids[1]])
        store.open(ids[0]) // revisit without resetting progress
        assertEquals(ids[0], store.currentId)
        assertEquals(setOf(ids[0]), store.tried)
        assertEquals(setOf(ids[1]), store.favorites)
        assertEquals("repeat", store.notes[ids[1]])
        store.saveNote(ids[1], "  ") // blank clears
        assertFalse(store.notes.containsKey(ids[1]))
        store.toggleFavorite(ids[1])
        assertTrue(store.favorites.isEmpty())
        store.toggleFavorite(ids[1])
        assertEquals(setOf(ids[1]), store.favorites)
        store.open("opora-99")
        store.markTried("opora-99")
        store.toggleFavorite("opora-99")
        store.saveNote("opora-99", "x")
        assertEquals(ids[0], store.currentId)
        assertEquals(setOf(ids[0]), store.tried)
        assertEquals(setOf(ids[1]), store.favorites)
        assertTrue(store.notes.isEmpty())
        store = OporaStore(prefs, course)
        assertEquals(ids[0], store.currentId)
        assertEquals(setOf(ids[0]), store.tried)
        assertEquals(setOf(ids[1]), store.favorites)
        assertTrue(store.notes.isEmpty())
        for (id in ids) {
            store.open(id)
            store.markTried(id)
            store = OporaStore(prefs, course)
            assertEquals(id, store.currentId)
        }
        assertEquals(ids.toSet(), store.tried)
    }
}
