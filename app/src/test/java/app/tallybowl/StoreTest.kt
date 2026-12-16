package app.tallybowl

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tallybowl.data.*
import app.tallybowl.model.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    @Test fun mealLifecycleAndPersistence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "diary-test.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, DiaryDatabase::class.java, name).allowMainThreadQueries().build()
        val day = 20700L
        val prefs = Profile(target = 1950, goal = Goal.MAINTAIN)
        val db = open()
        val store = Store(db)
        val initial = store.update(day) { put(prefs) }
        assertEquals(8, initial.items.size)
        assertEquals(0.0, initial.on(day).eaten(), 0.0)
        val first = initial.on(day).first().copy(status = Status.LOGGED)
        val breakfast = store.update(day) { put(first) }
        val lunch = breakfast.on(day)[1]
        val swap = Planner.suggest(day, Slot.LUNCH, prefs, swap = lunch).first()
        val revised = store.update(day) { put(swap) }
        assertEquals(first.calories(), revised.on(day).eaten(), 0.0)
        val logged = swap.copy(status = Status.LOGGED, amount = .5)
        repeat(2) { store.update(day) { put(logged) } }
        db.close()
        val db2 = open()
        val again = Store(db2)
        val read = again.update(day)
        assertEquals(first.calories() + logged.calories(), read.on(day).eaten(), .00001)
        assertEquals(4, read.on(day).size)
        assertEquals(initial.on(day+1), read.on(day+1))
        val next = again.update(day+1)
        assertEquals(read.on(day+1), next.on(day+1))
        assertEquals(0.0, next.on(day+1).eaten(), 0.0)
        assertEquals(read.on(day), next.on(day))
        val change = again.update(day+1) { put(prefs.copy(blocked="Milk,Soy,Peanuts,Tree nuts")) }
        assertEquals(read.on(day), change.on(day))
        assertTrue(change.on(day+1).all { it.recipe()!!.matches(change.profile!!) })
        again.erase()
        assertNull(again.update(day).profile)
        db2.close()
        context.deleteDatabase(name)
    }
}
