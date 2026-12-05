package com.futsch1.medtimer.feature.ui.medicine.tags

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.FrameLayout
import com.futsch1.medtimer.core.domain.model.Tag
import com.futsch1.medtimer.feature.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TagViewHolderTest {

    private fun createViewHolder(): TagViewHolder {
        val context = ContextThemeWrapper(
            RuntimeEnvironment.getApplication(),
            com.google.android.material.R.style.Theme_Material3_DayNight
        )
        val view = LayoutInflater.from(context).inflate(R.layout.tag, FrameLayout(context), false)
        return TagViewHolder(view)
    }

    @Test
    fun `rebinding a recycled holder leaves the previous tag unchanged`() {
        val holder = createViewHolder()
        val selectedTag = TagWithState(Tag("Tag A", 1), isSelected = true)
        val otherTag = TagWithState(Tag("Tag B", 2), isSelected = false)
        val changedTags = mutableListOf<TagWithState>()

        holder.bind(selectedTag, { changedTags.add(it) }, null)
        holder.bind(otherTag, { changedTags.add(it) }, null)

        assertTrue(selectedTag.isSelected)
        assertFalse(holder.chip.isChecked)
        assertEquals(emptyList<TagWithState>(), changedTags)
    }

    @Test
    fun `checking the chip selects the bound tag`() {
        val holder = createViewHolder()
        val tag = TagWithState(Tag("Tag A", 1), isSelected = false)
        val changedTags = mutableListOf<TagWithState>()
        holder.bind(tag, { changedTags.add(it) }, null)

        holder.chip.isChecked = true

        assertTrue(tag.isSelected)
        assertEquals(listOf(tag), changedTags)
    }
}
