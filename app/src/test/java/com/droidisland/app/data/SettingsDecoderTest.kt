package com.droidisland.app.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.droidisland.app.model.CutoutMode
import com.droidisland.app.model.DEFAULT_FEATURE_PRIORITIES
import com.droidisland.app.model.DEFAULT_MEDIA_LAYERS
import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarElementShape
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.MediaControlAlignment
import com.droidisland.app.model.canonicalFeatureOrder
import com.droidisland.app.model.canonicalMediaLayers
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDecoderTest {
    @Test
    fun legacyCutoutFlagsDecodeToSingleModeInSelectorOrder() {
        val expected = listOf(
            CutoutMode.CENTER, CutoutMode.LEFT, CutoutMode.RIGHT, CutoutMode.LEFT,
            CutoutMode.TEARDROP, CutoutMode.TEARDROP, CutoutMode.TEARDROP, CutoutMode.TEARDROP,
        )
        for (mask in expected.indices) {
            val settings = decodeIslandSettings(
                preferencesOf(
                    booleanPreferencesKey("is_left_cutout") to (mask and 1 != 0),
                    booleanPreferencesKey("is_right_cutout") to (mask and 2 != 0),
                    booleanPreferencesKey("is_teardrop_cutout") to (mask and 4 != 0),
                ),
            )
            assertEquals(expected[mask], settings.cutoutMode)
            assertEquals(expected[mask] == CutoutMode.LEFT, settings.isLeftCutout)
            assertEquals(expected[mask] == CutoutMode.RIGHT, settings.isRightCutout)
            assertEquals(expected[mask] == CutoutMode.TEARDROP, settings.isTeardropCutout)
        }
        assertEquals(CutoutMode.CENTER, decodeIslandSettings(preferencesOf()).cutoutMode)
    }

    @Test
    fun preferencesDecodeFeatureAndMediaListsWithSharedNormalization() {
        val feature = DEFAULT_FEATURE_PRIORITIES.last()
        val media = DEFAULT_MEDIA_LAYERS.last()
        val raw =
            preferencesOf(
                stringPreferencesKey("feature_priorities") to "${feature.name},${feature.name},unknown",
                stringPreferencesKey("media_layers_order") to "${media.name},${media.name},unknown",
                stringPreferencesKey("media_control_alignment") to "BROKEN",
            )
        val settings = decodeIslandSettings(raw)
        assertEquals(canonicalFeatureOrder(listOf(feature)), settings.featurePriorities)
        assertEquals(canonicalMediaLayers(listOf(media)), settings.mediaLayersOrder)
        assertEquals(MediaControlAlignment.CENTER, settings.mediaControlAlignment)
    }

    @Test
    fun unknownDroidbarPreferencesUseCompatibleDefaults() {
        val settings =
            decodeIslandSettings(
                preferencesOf(
                    stringPreferencesKey("droidbar_edge_side") to "TOP",
                    stringPreferencesKey("droidbar_element_shape") to "UNKNOWN",
                    stringPreferencesKey("droidbar_layout_mode") to "GRID_3",
                ),
            )
        assertEquals(DroidbarEdgeSide.RIGHT, settings.droidbarEdgeSide)
        assertEquals(DroidbarElementShape.COOKIE, settings.droidbarElementShape)
        assertEquals(DroidbarLayoutMode.LIST, settings.droidbarLayoutMode)
    }

    @Test
    fun legacyDroidbarKeysPreserveRecognizedValues() {
        val settings =
            decodeIslandSettings(
                preferencesOf(
                    stringPreferencesKey("droidbar_edge_side") to "LEFT",
                    stringPreferencesKey("droidbar_element_shape") to "FLOWER",
                    stringPreferencesKey("droidbar_layout_mode") to "GRID_3",
                    booleanPreferencesKey("droidbar_three_column_grid_enabled") to true,
                ),
            )
        assertEquals(DroidbarEdgeSide.LEFT, settings.droidbarEdgeSide)
        assertEquals(DroidbarElementShape.FLOWER, settings.droidbarElementShape)
        assertEquals(DroidbarLayoutMode.GRID_3, settings.droidbarLayoutMode)
    }
}
