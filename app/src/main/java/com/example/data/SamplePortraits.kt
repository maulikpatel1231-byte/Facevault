package com.example.data

import androidx.annotation.DrawableRes
import com.example.R

data class SamplePortrait(
    val id: String,
    val label: String,
    @param:DrawableRes val drawableRes: Int,
)

object SamplePortraits {
    val items: List<SamplePortrait> = listOf(
        SamplePortrait(
            id = "sample_a",
            label = "Arjun",
            drawableRes = R.drawable.img_sample_portrait_a_1798190254388,
        ),
        SamplePortrait(
            id = "sample_b",
            label = "Daniel",
            drawableRes = R.drawable.img_sample_portrait_b_1798190253325,
        ),
        SamplePortrait(
            id = "sample_c",
            label = "Priya",
            drawableRes = R.drawable.img_sample_portrait_c_1798190253214,
        ),
    )
}
