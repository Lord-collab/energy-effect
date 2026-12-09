package com.energyeffect.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow

/** Обёртка над `collectAsStateWithLifecycle` с явным начальным значением для Flow из Room. */
@Composable
fun <T> Flow<T>.collectAsStateWithLifecycleCompat(initial: T): State<T> =
    collectAsStateWithLifecycle(initialValue = initial)
