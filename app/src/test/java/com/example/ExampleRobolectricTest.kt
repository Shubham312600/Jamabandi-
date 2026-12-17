package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JamabandiDatabase
import com.example.data.portal.FormSelectField
import com.example.data.portal.SelectOption
import com.example.data.repository.JamabandiRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `dropdown cache hydrates cascading tehsil options locally`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, JamabandiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = JamabandiRepository(db.jamabandiDao())
            val districts = FormSelectField(
                name = "ctl00\$ddlDistrict",
                id = "ddlDistrict",
                label = "Select District",
                options = listOf(
                    SelectOption("-1", "--Select--", false),
                    SelectOption("19", "Palwal", true)
                ),
                selectedValue = "19",
                triggersPostBack = true
            )
            val tehsils = FormSelectField(
                name = "ctl00\$ddlTehsil",
                id = "ddlTehsil",
                label = "Select Tehsil",
                options = listOf(
                    SelectOption("-1", "--Select--", false),
                    SelectOption("101", "Palwal", false),
                    SelectOption("102", "Hodal", false)
                ),
                selectedValue = "-1",
                triggersPostBack = true
            )

            repo.cachePageDropdowns(
                sectionId = "nakal",
                selectFields = listOf(districts, tehsils),
                selectedValues = mapOf(districts.name to "19", tehsils.name to "-1")
            )

            val emptyChildPage = listOf(
                districts,
                tehsils.copy(options = listOf(SelectOption("-1", "--Select--", true)))
            )
            val (hydrated, hits) = repo.hydrateSelectFieldsFromCache(
                sectionId = "nakal",
                selectFields = emptyChildPage,
                selectedValues = mapOf(districts.name to "19"),
                preferCacheWhenLarger = true
            )

            assertEquals(1, hits)
            assertEquals(3, hydrated[1].options.size)
            assertEquals("Hodal", hydrated[1].options[2].label)

            val json = com.example.data.local.DropdownCacheSerializer.serializeOptions(tehsils.options)
            val restored = com.example.data.local.DropdownCacheSerializer.deserializeOptions(json)
            assertEquals(tehsils.options, restored)
        } finally {
            db.close()
        }
    }
}
