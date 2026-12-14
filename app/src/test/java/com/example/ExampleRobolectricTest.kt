package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DoseKeeperRepository
import com.example.data.local.AppDatabase
import com.example.domain.DoseStatus
import com.example.domain.LocalDay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: DoseKeeperRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DoseKeeperRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name is DoseKeeper`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DoseKeeper", appName)
    }

    @Test
    fun `marking dose taken reduces remaining stock and undo restores it`() = runTest {
        val today = LocalDay.today()
        val demoUserId = repository.startDemoAccount(today)

        val calciumId = "${demoUserId}_m3"
        val humairaId = "${demoUserId}_humaira"
        val calciumBefore = repository.getMedicineById(calciumId)!!
        val initialStock = calciumBefore.stock

        repository.setDoseStatus(today, humairaId, calciumId, "13:00", DoseStatus.TAKEN)
        val calciumAfterTaken = repository.getMedicineById(calciumId)!!
        assertEquals(initialStock - 1, calciumAfterTaken.stock)

        repository.setDoseStatus(today, humairaId, calciumId, "13:00", null)
        val calciumAfterUndo = repository.getMedicineById(calciumId)!!
        assertEquals(initialStock, calciumAfterUndo.stock)
    }

    @Test
    fun `seeded profiles isolate medicines per family member`() = runTest {
        val demoUserId = repository.startDemoAccount()
        val profiles = repository.getAllProfilesOnce()
        val meds = repository.getAllMedicinesOnce()

        assertEquals(3, profiles.size)
        val upamaMeds = meds.filter { it.profileId == "${demoUserId}_upama" }
        assertEquals(2, upamaMeds.size)
        assertTrue(upamaMeds.all { it.name in setOf("Metformin", "Losartan") })
    }
}
