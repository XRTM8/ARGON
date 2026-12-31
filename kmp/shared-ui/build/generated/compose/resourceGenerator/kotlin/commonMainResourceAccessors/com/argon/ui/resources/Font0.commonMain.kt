@file:OptIn(InternalResourceApi::class)

package com.argon.ui.resources

import kotlin.OptIn
import kotlin.String
import kotlin.collections.MutableMap
import org.jetbrains.compose.resources.FontResource
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.ResourceItem

private const val MD: String = "composeResources/com.argon.ui.resources/"

public val Res.font.ibm_plex_sans_arabic_bold: FontResource by lazy {
      FontResource("font:ibm_plex_sans_arabic_bold", setOf(
        ResourceItem(setOf(), "${MD}font/ibm_plex_sans_arabic_bold.ttf", -1, -1),
      ))
    }

public val Res.font.ibm_plex_sans_arabic_medium: FontResource by lazy {
      FontResource("font:ibm_plex_sans_arabic_medium", setOf(
        ResourceItem(setOf(), "${MD}font/ibm_plex_sans_arabic_medium.ttf", -1, -1),
      ))
    }

public val Res.font.ibm_plex_sans_arabic_regular: FontResource by lazy {
      FontResource("font:ibm_plex_sans_arabic_regular", setOf(
        ResourceItem(setOf(), "${MD}font/ibm_plex_sans_arabic_regular.ttf", -1, -1),
      ))
    }

public val Res.font.ibm_plex_sans_arabic_semibold: FontResource by lazy {
      FontResource("font:ibm_plex_sans_arabic_semibold", setOf(
        ResourceItem(setOf(), "${MD}font/ibm_plex_sans_arabic_semibold.ttf", -1, -1),
      ))
    }

@InternalResourceApi
internal fun _collectCommonMainFont0Resources(map: MutableMap<String, FontResource>) {
  map.put("ibm_plex_sans_arabic_bold", Res.font.ibm_plex_sans_arabic_bold)
  map.put("ibm_plex_sans_arabic_medium", Res.font.ibm_plex_sans_arabic_medium)
  map.put("ibm_plex_sans_arabic_regular", Res.font.ibm_plex_sans_arabic_regular)
  map.put("ibm_plex_sans_arabic_semibold", Res.font.ibm_plex_sans_arabic_semibold)
}
