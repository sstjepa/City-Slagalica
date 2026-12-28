// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceStateTest {
    private val poi = PoiEntity(authorUid = "autor", answeredBy = listOf("gost"))

    @Test
    fun `the author has nothing to answer and the others do until they are right`() {
        assertEquals(PlaceState.OWN, poi.stateFor("autor"))
        assertEquals(PlaceState.SOLVED, poi.stateFor("gost"))
        assertEquals(PlaceState.UNSOLVED, poi.stateFor("neko"))
    }

    @Test
    fun `an own place answered before this rule stays solved`() =
        assertEquals(PlaceState.SOLVED, poi.copy(answeredBy = listOf("autor")).stateFor("autor"))

    @Test
    fun `a place whose author left belongs to nobody`() =
        assertEquals(PlaceState.UNSOLVED, poi.copy(authorUid = "").stateFor(null))
}
