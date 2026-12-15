package com.vm.fileexplorer.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object VmRadius {
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val pill = 50
}

val VmShapes = Shapes(
    small = RoundedCornerShape(VmRadius.small),
    medium = RoundedCornerShape(VmRadius.medium),
    large = RoundedCornerShape(VmRadius.large),
    extraLarge = RoundedCornerShape(VmRadius.large)
)
