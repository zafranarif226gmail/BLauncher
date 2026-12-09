/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.serialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeStructure
import kotlinx.serialization.serializer

/**
 * A typed Compose-state back stack compatible with the API-21 Navigation3 alpha line.
 *
 * The backing [SnapshotStateList] makes mutations observable to Navigation3 and Compose. A custom
 * serializer keeps the same process-restoration behavior as the newer Navigation3 back-stack API.
 */
@Serializable(with = NavBackStackSerializer::class)
class NavBackStack<T : NavKey> private constructor(
    private val entries: SnapshotStateList<T>,
) : MutableList<T> by entries {
    constructor(vararg elements: T) : this(
        mutableStateListOf<T>().apply { addAll(elements) }
    )

    fun toList(): List<T> = entries.toList()

    override fun equals(other: Any?): Boolean = entries == other
    override fun hashCode(): Int = entries.hashCode()
    override fun toString(): String = entries.toString()

    companion object {
        internal fun <T : NavKey> from(elements: List<T>): NavBackStack<T> =
            NavBackStack(mutableStateListOf<T>().apply { addAll(elements) })
    }
}

/** Serializes a back stack as a list using the supplied key serializer. */
class NavBackStackSerializer<T : NavKey>(
    private val elementSerializer: KSerializer<T>,
) : KSerializer<NavBackStack<T>> {
    private val listSerializer = ListSerializer(elementSerializer)

    override val descriptor: SerialDescriptor = listSerializer.descriptor

    override fun serialize(encoder: Encoder, value: NavBackStack<T>) {
        listSerializer.serialize(encoder, value.toList())
    }

    override fun deserialize(decoder: Decoder): NavBackStack<T> =
        NavBackStack.from(listSerializer.deserialize(decoder))
}

/**
 * Serializes Android Navigation3 keys by their concrete class name, allowing the open key
 * hierarchies used by the launcher to be restored without a hand-maintained subtype registry.
 */
@OptIn(InternalSerializationApi::class)
class NavKeySerializer<T : NavKey> : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("PolymorphicData") {
            element("type", serialDescriptor<String>())
            element("payload", buildClassSerialDescriptor("Any"))
        }

    @Suppress("UNCHECKED_CAST")
    override fun serialize(encoder: Encoder, value: T) {
        encoder.encodeStructure(descriptor) {
            encodeStringElement(descriptor, 0, value::class.java.name)
            val concreteSerializer = value::class.serializer() as KSerializer<T>
            encodeSerializableElement(descriptor, 1, concreteSerializer, value)
        }
    }

    @Suppress("UNCHECKED_CAST")
    override fun deserialize(decoder: Decoder): T = decoder.decodeStructure(descriptor) {
        val className = decodeStringElement(descriptor, decodeElementIndex(descriptor))
        val concreteSerializer = Class.forName(className).kotlin.serializer() as KSerializer<T>
        decodeSerializableElement(descriptor, decodeElementIndex(descriptor), concreteSerializer)
    }
}
