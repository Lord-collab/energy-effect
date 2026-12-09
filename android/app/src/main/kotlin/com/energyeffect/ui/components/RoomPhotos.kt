package com.energyeffect.ui.components

import androidx.annotation.DrawableRes
import com.energyeffect.R

/** Фото комнат лежат ресурсами: сеть для них не нужна. */
@DrawableRes
fun roomPhoto(code: String): Int? = when (code) {
    "ROOM_KITCHEN" -> R.drawable.room_kitchen
    "ROOM_KIDS" -> R.drawable.room_kids
    "ROOM_BEDROOM" -> R.drawable.room_bedroom
    "ROOM_BATHROOM" -> R.drawable.room_bathroom
    "ROOM_UTILITY" -> R.drawable.room_utility
    "ROOM_OFFICE" -> R.drawable.room_office
    "ROOM_LIVING" -> R.drawable.room_living
    "ROOM_HALLWAY" -> R.drawable.room_hallway
    else -> null
}
