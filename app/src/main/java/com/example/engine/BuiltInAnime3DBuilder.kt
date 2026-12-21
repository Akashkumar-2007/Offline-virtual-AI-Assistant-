package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Builds the built-in non-chibi, tall 1:7.2 proportioned theatrical Hydro-idol 3D anime heroine.
 * Features refined feminine proportions, sculpted multi-ring hourglass bodice, tailored swallowtail
 * coat with metallic gold filigree & buttons, pleated ivory petal underskirt, tilted miniature
 * regal top hat with sapphire ribbon & glowing cyan gem, silky ice-white hair with cobalt-blue
 * inner streaks and cascading twin-ribbons, slender contoured legs, and heeled stage boots.
 *
 * Uses pure articulated part pivots so the GPU GLES2 Genshin-style toon renderer animates
 * walking, dancing, hair/coat-tail sway, blinking, and lip-sync smoothly on Unisoc T760.
 */
object BuiltInAnime3DBuilder {

    // Theatrical Hydro-stage palette: ivory porcelain, midnight sapphire, electric cyan & antique gold
    private val SKIN = floatArrayOf(1.00f, 0.91f, 0.88f, 1.0f)
    private val BLUSH = floatArrayOf(0.98f, 0.66f, 0.72f, 1.0f)
    private val HAIR_SILVER = floatArrayOf(0.86f, 0.93f, 1.00f, 1.0f)
    private val HAIR_ICE = floatArrayOf(0.56f, 0.79f, 0.99f, 1.0f)
    private val HAIR_COBALT = floatArrayOf(0.14f, 0.36f, 0.88f, 1.0f)
    private val HAIR_CYAN_TIP = floatArrayOf(0.24f, 0.88f, 1.00f, 1.0f)

    private val EYE_WHITE = floatArrayOf(0.98f, 0.99f, 1.00f, 1.0f)
    private val EYE_DEEP = floatArrayOf(0.05f, 0.16f, 0.56f, 1.0f)
    private val EYE_MID = floatArrayOf(0.16f, 0.52f, 0.98f, 1.0f)
    private val EYE_GLOW = floatArrayOf(0.45f, 0.92f, 1.00f, 1.0f)
    private val EYE_PUPIL = floatArrayOf(0.02f, 0.06f, 0.22f, 1.0f)
    private val LASH_INK = floatArrayOf(0.05f, 0.08f, 0.22f, 1.0f)
    private val MOUTH_ROSE = floatArrayOf(0.92f, 0.44f, 0.54f, 1.0f)

    private val COAT_NAVY = floatArrayOf(0.07f, 0.14f, 0.36f, 1.0f)
    private val COAT_ROYAL = floatArrayOf(0.12f, 0.30f, 0.74f, 1.0f)
    private val OUTFIT_IVORY = floatArrayOf(0.95f, 0.97f, 1.00f, 1.0f)
    private val OUTFIT_WHITE_BLUE = floatArrayOf(0.84f, 0.91f, 0.99f, 1.0f)
    private val GOLD = floatArrayOf(0.95f, 0.78f, 0.34f, 1.0f)
    private val HYDRO_GEM = floatArrayOf(0.26f, 0.92f, 1.00f, 1.0f)
    private val STOCKING_DARK = floatArrayOf(0.08f, 0.13f, 0.28f, 1.0f)

    // True 1:7.2 tall anime heroine proportions (total height ~1.92m, boots grounded at y = 0.0)
    private const val HEAD_CY = 1.665f
    private const val HEAD_PIVOT_Y = 1.515f
    private const val SHOULDER_X = 0.145f
    private const val SHOULDER_Y = 1.395f
    private const val HIP_X = 0.066f
    private const val HIP_Y = 1.01f

    fun build(): Model3DAsset {
        val parts = ArrayList<MeshPart>(96)

        // ===== 1. REFINED ANIME HEAD (slender oval, tapered jawline, delicate chin) =====
        parts.add(
            ellipsoid(
                name = "head_skin",
                cx = 0f, cy = HEAD_CY, cz = 0f,
                rx = 0.122f, ry = 0.134f, rz = 0.118f,
                stacks = 20, slices = 26,
                color = SKIN, role = PartRole.HEAD, pivotY = HEAD_PIVOT_Y,
                outlineThickness = 0.0042f, specStrength = 0.08f, chinTaper = 0.34f
            )
        )
        // Subtle tiny sculpted nose highlight dot
        parts.add(
            ellipsoid(
                name = "nose_tip",
                cx = 0f, cy = HEAD_CY - 0.022f, cz = 0.116f,
                rx = 0.007f, ry = 0.011f, rz = 0.009f,
                stacks = 6, slices = 8,
                color = SKIN, role = PartRole.HEAD, pivotY = HEAD_PIVOT_Y,
                outlineEnabled = false, specStrength = 0.25f
            )
        )
        // Soft delicate blush ovals
        for (side in listOf(-1f, 1f)) {
            parts.add(
                ellipsoid(
                    name = if (side < 0) "blush_l" else "blush_r",
                    cx = side * 0.064f, cy = HEAD_CY - 0.032f, cz = 0.098f,
                    rx = 0.022f, ry = 0.008f, rz = 0.007f,
                    stacks = 5, slices = 8,
                    color = BLUSH, role = PartRole.HEAD, pivotY = HEAD_PIVOT_Y,
                    outlineEnabled = false, isUnlit = true
                )
            )
        }

        // ===== 2. EXPRESSIVE TEARDROP HYDRO-SAPPHIRE EYES (SYMMETRIC, ZERO WINK) =====
        for (side in listOf(-1f, 1f)) {
            val tag = if (side < 0) "l" else "r"
            val ex = side * 0.050f
            val ey = HEAD_CY - 0.002f
            val ez = 0.106f

            // Crisp sclera
            parts.add(
                ellipsoid("eye_white_$tag", ex, ey, ez, 0.030f, 0.030f, 0.010f, 8, 12, EYE_WHITE, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Deep royal sapphire upper iris
            parts.add(
                ellipsoid("eye_iris_deep_$tag", ex, ey + 0.001f, ez + 0.006f, 0.022f, 0.026f, 0.007f, 8, 12, EYE_DEEP, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Vivid azure mid iris
            parts.add(
                ellipsoid("eye_iris_mid_$tag", ex, ey - 0.004f, ez + 0.008f, 0.018f, 0.019f, 0.006f, 7, 10, EYE_MID, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Glowing ice-cyan droplet lower rim inside iris
            parts.add(
                ellipsoid("eye_iris_glow_$tag", ex, ey - 0.011f, ez + 0.010f, 0.014f, 0.010f, 0.005f, 6, 10, EYE_GLOW, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Dark pupil
            parts.add(
                ellipsoid("eye_pupil_$tag", ex, ey + 0.001f, ez + 0.011f, 0.010f, 0.013f, 0.005f, 6, 10, EYE_PUPIL, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Double starlight catchlights
            parts.add(
                ellipsoid("eye_catch1_$tag", ex - side * 0.007f, ey + 0.010f, ez + 0.013f, 0.0065f, 0.0065f, 0.004f, 5, 8, EYE_WHITE, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            parts.add(
                ellipsoid("eye_catch2_$tag", ex + side * 0.007f, ey - 0.007f, ez + 0.013f, 0.0038f, 0.0038f, 0.003f, 5, 8, EYE_WHITE, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Elegant winged upper eyelash arch
            parts.add(
                ellipsoid("eye_lash_$tag", ex + side * 0.002f, ey + 0.025f, ez + 0.007f, 0.034f, 0.0065f, 0.008f, 6, 12, LASH_INK, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Fine arched eyebrow
            parts.add(
                ellipsoid("brow_$tag", ex, ey + 0.049f, ez + 0.003f, 0.028f, 0.0032f, 0.005f, 5, 8, HAIR_COBALT, PartRole.HEAD, pivotY = HEAD_PIVOT_Y, outlineEnabled = false, isUnlit = true)
            )
            // Symmetric blinking eyelid
            parts.add(
                ellipsoid(
                    name = "eyelid_$tag",
                    cx = ex, cy = ey, cz = ez + 0.009f,
                    rx = 0.033f, ry = 0.033f, rz = 0.010f,
                    stacks = 6, slices = 10,
                    color = SKIN,
                    role = if (side < 0) PartRole.EYELID_LEFT else PartRole.EYELID_RIGHT,
                    pivotX = ex, pivotY = ey + 0.030f, pivotZ = ez + 0.009f,
                    outlineEnabled = false, specStrength = 0f
                )
            )
        }

        // Refined dainty lip-sync mouth
        parts.add(
            ellipsoid(
                name = "mouth",
                cx = 0f, cy = HEAD_CY - 0.068f, cz = 0.102f,
                rx = 0.015f, ry = 0.009f, rz = 0.008f,
                stacks = 6, slices = 10,
                color = MOUTH_ROSE, role = PartRole.MOUTH,
                pivotX = 0f, pivotY = HEAD_CY - 0.066f, pivotZ = 0.102f,
                outlineEnabled = false, isUnlit = true
            )
        )

        // ===== 3. SILKY ICE-WHITE & COBALT-STREAKED ANIME HAIR + TILTED MINI TOP HAT =====
        // Smooth sculpted outer crown volume
        parts.add(
            ellipsoid(
                name = "hair_crown",
                cx = 0f, cy = HEAD_CY + 0.024f, cz = -0.014f,
                rx = 0.144f, ry = 0.144f, rz = 0.138f,
                stacks = 18, slices = 24,
                color = HAIR_SILVER, role = PartRole.HEAD, pivotY = HEAD_PIVOT_Y,
                outlineThickness = 0.0046f, specStrength = 0.50f, hairSheen = 1.0f
            )
        )
        // Royal cobalt inner hair layer visible behind neck & shoulders
        parts.add(
            taperedLock(
                "hair_back_inner",
                0f, HEAD_CY + 0.04f, -0.085f,
                0f, HEAD_CY - 0.24f, -0.135f,
                0.118f, 0.072f, HAIR_COBALT, PartRole.HEAD, HEAD_PIVOT_Y
            )
        )

        // 9 delicate layered asymmetric forehead bangs (alternating silver-white & glacier blue streaks)
        for (i in -4..4) {
            val angle = i * 0.145f
            val bx = sin(angle) * 0.122f
            val bz = cos(angle) * 0.126f
            val len = 0.112f - abs(i) * 0.007f + if (i == 1) 0.014f else 0f
            val lockColor = when {
                i == -2 || i == 2 -> HAIR_ICE
                i == 0 -> HAIR_SILVER
                i == 3 -> HAIR_COBALT
                else -> HAIR_SILVER
            }
            parts.add(
                taperedLock(
                    name = "bang_$i",
                    sx = bx * 0.85f, sy = HEAD_CY + 0.115f, sz = bz * 0.78f,
                    ex = bx * 1.02f + (if (i < 0) -0.008f else 0.008f),
                    ey = HEAD_CY + 0.115f - len,
                    ez = bz * 1.04f,
                    rStart = 0.024f, rEnd = 0.0035f,
                    color = lockColor, role = PartRole.HEAD, pivotY = HEAD_PIVOT_Y
                )
            )
        }

        // Delicate framing cheek-side locks with cyan-tinted tips
        for (side in listOf(-1f, 1f)) {
            parts.add(
                taperedLock(
                    "sidelock_top_$side",
                    side * 0.122f, HEAD_CY + 0.04f, 0.048f,
                    side * 0.128f, HEAD_CY - 0.17f, 0.056f,
                    0.028f, 0.009f, HAIR_SILVER, PartRole.HEAD, HEAD_PIVOT_Y
                )
            )
            parts.add(
                taperedLock(
                    "sidelock_tip_$side",
                    side * 0.126f, HEAD_CY - 0.14f, 0.054f,
                    side * 0.114f, HEAD_CY - 0.25f, 0.050f,
                    0.012f, 0.003f, HAIR_CYAN_TIP, PartRole.HEAD, HEAD_PIVOT_Y
                )
            )
        }

        // Graceful curved ahoge crest strand on top of head
        parts.add(
            sweptTube(
                name = "ahoge",
                centers = listOf(
                    floatArrayOf(0f, HEAD_CY + 0.155f, 0.01f, 0.012f),
                    floatArrayOf(0.028f, HEAD_CY + 0.215f, 0.02f, 0.009f),
                    floatArrayOf(0.072f, HEAD_CY + 0.205f, 0.02f, 0.006f),
                    floatArrayOf(0.095f, HEAD_CY + 0.165f, 0.01f, 0.003f)
                ),
                slices = 8, color = HAIR_SILVER, role = PartRole.HEAD,
                px = 0f, py = HEAD_PIVOT_Y, pz = 0f,
                outlineThickness = 0.0035f, specStrength = 0.6f, hairSheen = 1.0f
            )
        )

        // Two long cascading theatrical twin-ribbon hair locks (flowing from behind ears down past hips!)
        for (side in listOf(-1f, 1f)) {
            val role = if (side < 0) PartRole.HAIR_LEFT else PartRole.HAIR_RIGHT
            val px = side * 0.112f
            val py = HEAD_CY + 0.03f
            val pz = -0.072f
            parts.add(
                sweptTwinRibbon(
                    name = if (side < 0) "ribbon_hair_outer_l" else "ribbon_hair_outer_r",
                    side = side, px = px, py = py, pz = pz,
                    length = 1.06f, color = HAIR_ICE, role = role
                )
            )
            parts.add(
                sweptTwinRibbon(
                    name = if (side < 0) "ribbon_hair_inner_l" else "ribbon_hair_inner_r",
                    side = side, px = px - side * 0.015f, py = py - 0.02f, pz = pz - 0.032f,
                    length = 1.12f, color = HAIR_COBALT, role = role, scale = 0.78f
                )
            )
            // Glowing cyan tip accents at the bottom ends
            parts.add(
                ellipsoid(
                    name = if (side < 0) "hair_gem_l" else "hair_gem_r",
                    cx = px + side * 0.06f, cy = py - 0.04f, cz = pz + 0.03f,
                    rx = 0.022f, ry = 0.022f, rz = 0.016f,
                    stacks = 6, slices = 8,
                    color = HYDRO_GEM, role = role, px = px, py = py, pz = pz,
                    outlineEnabled = false, isUnlit = true
                )
            )
        }

        // Signature tilted miniature theatrical top hat (midnight navy + gold trim + glowing cyan gem + white plume)
        buildTiltedTopHat(parts, pivotY = HEAD_PIVOT_Y)

        // ===== 4. SLENDER NECK & SCULPTED HOURGLASS THEATRICAL BODICE =====
        parts.add(
            lathedProfile(
                name = "neck",
                rings = listOf(
                    floatArrayOf(1.44f, 0.035f, 0.032f, 0f),
                    floatArrayOf(1.50f, 0.030f, 0.029f, 0f),
                    floatArrayOf(1.57f, 0.032f, 0.030f, 0f)
                ),
                slices = 14, color = SKIN, role = PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.0038f
            )
        )
        // Sculpted satin ivory vest + royal blue waist corset (true feminine hourglass!)
        parts.add(
            lathedProfile(
                name = "bodice_upper",
                rings = listOf(
                    floatArrayOf(1.22f, 0.088f, 0.068f, 0.004f),
                    floatArrayOf(1.28f, 0.106f, 0.094f, 0.016f), // subtle bust curve
                    floatArrayOf(1.35f, 0.114f, 0.088f, 0.012f),
                    floatArrayOf(1.42f, 0.122f, 0.072f, 0.000f),
                    floatArrayOf(1.45f, 0.068f, 0.056f, 0.000f)
                ),
                slices = 20, color = OUTFIT_IVORY, role = PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.0042f, specStrength = 0.24f
            )
        )
        // Deep royal-blue fitted waist corset / waistcoat
        parts.add(
            lathedProfile(
                name = "corset_waist",
                rings = listOf(
                    floatArrayOf(1.04f, 0.096f, 0.076f, 0.002f),
                    floatArrayOf(1.12f, 0.078f, 0.064f, 0.004f), // slim waist!
                    floatArrayOf(1.23f, 0.090f, 0.070f, 0.005f)
                ),
                slices = 20, color = COAT_NAVY, role = PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.0042f, specStrength = 0.30f
            )
        )
        // Gold decorative buttons & collar trim
        for (i in 0 until 3) {
            val by = 1.09f + i * 0.048f
            for (sx in listOf(-0.024f, 0.024f)) {
                parts.add(
                    ellipsoid("btn_${i}_$sx", sx, by, 0.074f, 0.008f, 0.008f, 0.006f, 5, 8, GOLD, PartRole.BODY, pivotY = 1.05f, outlineEnabled = false, specStrength = 0.9f, metallic = 1.0f)
                )
            }
        }
        // Tailored sapphire shoulder mantle & crisp white ruffled jabot cravat
        parts.add(
            lathedProfile(
                name = "shoulder_capelet",
                rings = listOf(
                    floatArrayOf(1.36f, 0.158f, 0.102f, -0.006f),
                    floatArrayOf(1.41f, 0.146f, 0.088f, -0.004f),
                    floatArrayOf(1.46f, 0.064f, 0.056f, 0.000f)
                ),
                slices = 20, color = COAT_ROYAL, role = PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.0042f, specStrength = 0.25f
            )
        )
        // Ruffled jabot chest bow + glowing teardrop Hydro brooch
        parts.add(
            ellipsoid("jabot_ruffle", 0f, 1.355f, 0.088f, 0.036f, 0.046f, 0.022f, 8, 10, OUTFIT_IVORY, PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.0032f)
        )
        parts.add(
            ellipsoid("hydro_brooch", 0f, 1.380f, 0.108f, 0.015f, 0.022f, 0.012f, 6, 8, HYDRO_GEM, PartRole.BODY, pivotY = 1.05f, outlineEnabled = false, isUnlit = true)
        )
        for (side in listOf(-1f, 1f)) {
            parts.add(
                ellipsoid("bow_wing_$side", side * 0.038f, 1.378f, 0.098f, 0.030f, 0.016f, 0.011f, 6, 8, COAT_ROYAL, PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.003f)
            )
        }
        // Metallic gold waist belt ring
        parts.add(
            lathedProfile(
                name = "gold_belt",
                rings = listOf(
                    floatArrayOf(1.035f, 0.100f, 0.080f, 0.002f),
                    floatArrayOf(1.062f, 0.094f, 0.075f, 0.003f)
                ),
                slices = 20, color = GOLD, role = PartRole.BODY, pivotY = 1.05f, outlineEnabled = false, specStrength = 0.95f, metallic = 1.0f
            )
        )

        // ===== 5. DOUBLE-LAYER PETAL SKIRT & ASYMMETRIC SWALLOWTAIL COAT TAILS =====
        // Inner crisp ivory pleated petal skirt
        parts.add(
            pleatedSkirt("skirt_ivory", 1.05f, 0.72f, 0.096f, 0.255f, pleats = 14, color = OUTFIT_IVORY, role = PartRole.SKIRT, pivotY = 1.05f, outlineThickness = 0.004f)
        )
        parts.add(
            pleatedSkirt("skirt_gold_hem", 0.745f, 0.715f, 0.244f, 0.260f, pleats = 14, color = GOLD, role = PartRole.SKIRT, pivotY = 1.05f, outlineEnabled = false, metallic = 1.0f, specStrength = 0.9f)
        )
        // Outer deep royal-blue dramatic swallowtail coat tails sweeping behind her legs!
        for (side in listOf(-1f, 1f)) {
            parts.add(
                coatTailPanel(
                    name = if (side < 0) "coattail_l" else "coattail_r",
                    side = side,
                    color = COAT_NAVY,
                    trimColor = GOLD,
                    pivotY = 1.05f
                )
            )
            // Gold edge highlight ribbon along outer tail
            parts.add(
                coatTailTrim(
                    name = if (side < 0) "coattail_trim_l" else "coattail_trim_r",
                    side = side,
                    color = GOLD,
                    pivotY = 1.05f
                )
            )
        }
        // Decorative blue rear sash bow at lower back
        parts.add(
            ellipsoid("back_bow_c", 0f, 1.06f, -0.096f, 0.024f, 0.022f, 0.020f, 6, 8, COAT_ROYAL, PartRole.BODY, pivotY = 1.05f, outlineThickness = 0.003f)
        )

        // ===== 6. SLENDER ARMS, TAILORED PUFFED SLEEVES, RUFFLED CUFFS & HANDS =====
        for (side in listOf(-1f, 1f)) {
            val tag = if (side < 0) "l" else "r"
            val role = if (side < 0) PartRole.LEFT_ARM else PartRole.RIGHT_ARM
            val sx = side * SHOULDER_X

            // Regal tailored puff sleeve
            parts.add(
                ellipsoid("sleeve_puff_$tag", sx + side * 0.01f, SHOULDER_Y - 0.01f, 0f, 0.044f, 0.052f, 0.042f, 10, 12, COAT_ROYAL, role, sx, SHOULDER_Y, 0f, outlineThickness = 0.0038f)
            )
            // Fitted midnight-blue sleeve extending to forearm
            parts.add(
                sweptTube(
                    "arm_upper_$tag",
                    listOf(
                        floatArrayOf(sx, SHOULDER_Y - 0.03f, 0f, 0.031f),
                        floatArrayOf(sx + side * 0.042f, 1.15f, 0.006f, 0.024f),
                        floatArrayOf(sx + side * 0.072f, 0.94f, 0.018f, 0.020f)
                    ),
                    slices = 10, color = COAT_NAVY, role = role, px = sx, py = SHOULDER_Y, pz = 0f, outlineThickness = 0.0036f
                )
            )
            // Crisp ivory ruffled theatrical cuff & gold ring
            parts.add(
                cylinder("cuff_gold_$tag", sx + side * 0.068f, 0.96f, 0.98f, 0.027f, 0.024f, 10, GOLD, role, sx, SHOULDER_Y, 0f, outlineEnabled = false, specStrength = 0.9f, metallic = 1.0f)
            )
            parts.add(
                cylinder("cuff_ruffle_$tag", sx + side * 0.074f, 0.90f, 0.96f, 0.038f, 0.026f, 12, OUTFIT_IVORY, role, sx, SHOULDER_Y, 0f, outlineThickness = 0.003f)
            )
            // Slender pale hand
            parts.add(
                ellipsoid("hand_$tag", sx + side * 0.078f, 0.865f, 0.022f, 0.019f, 0.034f, 0.014f, 8, 10, SKIN, role, sx, SHOULDER_Y, 0f, outlineThickness = 0.003f)
            )
        }

        // ===== 7. LONG GRACEFUL CONTURED LEGS & TAILORED HEELED STAGE BOOTS =====
        for (side in listOf(-1f, 1f)) {
            val tag = if (side < 0) "l" else "r"
            val role = if (side < 0) PartRole.LEFT_LEG else PartRole.RIGHT_LEG
            val hx = side * HIP_X
            val stockingColor = if (side < 0) STOCKING_DARK else OUTFIT_WHITE_BLUE // subtle asymmetric theatrical styling!

            // Sculpted feminine thigh -> knee -> calf -> ankle contour!
            parts.add(
                lathedProfileAt(
                    name = "thigh_$tag", cx = hx,
                    rings = listOf(
                        floatArrayOf(0.58f, 0.041f, 0.042f, 0.002f),
                        floatArrayOf(0.72f, 0.048f, 0.049f, 0.000f),
                        floatArrayOf(0.86f, 0.056f, 0.058f, -0.002f),
                        floatArrayOf(1.01f, 0.060f, 0.062f, 0.000f)
                    ),
                    slices = 14, color = SKIN, role = role, px = hx, py = HIP_Y, pz = 0f, outlineThickness = 0.004f
                )
            )
            // Sculpted calf with knee taper & stocking/boot transition
            parts.add(
                lathedProfileAt(
                    name = "calf_$tag", cx = hx,
                    rings = listOf(
                        floatArrayOf(0.16f, 0.027f, 0.029f, -0.002f), // ankle
                        floatArrayOf(0.32f, 0.036f, 0.039f, -0.006f),
                        floatArrayOf(0.45f, 0.042f, 0.045f, -0.008f), // calf curve
                        floatArrayOf(0.58f, 0.040f, 0.041f, 0.002f)   // knee
                    ),
                    slices = 14, color = stockingColor, role = role, px = hx, py = HIP_Y, pz = 0f, outlineThickness = 0.004f
                )
            )
            // Subtle gold garter band ring
            parts.add(
                cylinder("garter_gold_$tag", hx, 0.56f, 0.585f, 0.044f, 0.044f, 12, GOLD, role, hx, HIP_Y, 0f, outlineEnabled = false, specStrength = 0.9f, metallic = 1.0f)
            )
            // Tailored high-cuff heeled stage boot
            parts.add(
                lathedProfileAt(
                    name = "boot_shaft_$tag", cx = hx,
                    rings = listOf(
                        floatArrayOf(0.05f, 0.034f, 0.042f, 0.004f),
                        floatArrayOf(0.16f, 0.032f, 0.035f, -0.002f),
                        floatArrayOf(0.24f, 0.040f, 0.041f, -0.003f)
                    ),
                    slices = 14, color = COAT_NAVY, role = role, px = hx, py = HIP_Y, pz = 0f, outlineThickness = 0.004f, specStrength = 0.35f
                )
            )
            // Boot gold top buckle ring
            parts.add(
                cylinder("boot_trim_$tag", hx, 0.225f, 0.245f, 0.042f, 0.043f, 12, GOLD, role, hx, HIP_Y, 0f, outlineEnabled = false, specStrength = 0.9f, metallic = 1.0f)
            )
            // Slender pointed boot toe facing +Z
            parts.add(
                ellipsoid("boot_toe_$tag", hx, 0.036f, 0.048f, 0.034f, 0.028f, 0.088f, 8, 12, COAT_ROYAL, role, hx, HIP_Y, 0f, outlineThickness = 0.004f, specStrength = 0.4f)
            )
            // Sleek small stage heel resting cleanly at y = 0.0
            parts.add(
                cylinder("boot_heel_$tag", hx, 0.002f, 0.046f, 0.015f, 0.020f, 10, GOLD, role, hx, HIP_Y, 0f, outlineEnabled = false, metallic = 1.0f, specStrength = 0.9f)
            )
            // Glowing cyan Hydro sole accent strip
            parts.add(
                ellipsoid("boot_sole_$tag", hx, 0.008f, 0.046f, 0.035f, 0.009f, 0.086f, 6, 10, HYDRO_GEM, role, hx, HIP_Y, 0f, outlineEnabled = false, isUnlit = true)
            )
        }

        // Guarantee 100% outward CCW triangle winding on EVERY part so inverted-hull
        // outlines never cover front faces or create blank patches!
        for (part in parts) {
            MeshGeometryUtils.ensureOutwardWinding(part.positions, part.normals)
        }

        val totalVerts = parts.sumOf { it.vertexCount }
        val totalTris = parts.sumOf { it.triangleCount }
        return Model3DAsset(
            title = "Aiko 3D Regal",
            author = "Built-in",
            parts = parts,
            vertexCount = totalVerts,
            triangleCount = totalTris,
            hasTexture = false,
            normHeight = 1.92f
        )
    }

    private fun buildTiltedTopHat(parts: MutableList<MeshPart>, pivotY: Float) {
        val hatCx = -0.052f
        val hatCy = HEAD_CY + 0.122f
        val hatCz = 0.008f
        val tiltRad = 0.28f // jaunty ~16 deg side tilt

        fun transformHat(part: MeshPart): MeshPart {
            val ct = cos(tiltRad)
            val st = sin(tiltRad)
            val p = part.positions
            val n = part.normals
            var i = 0
            while (i + 2 < p.size) {
                val dx = p[i] - hatCx
                val dy = p[i + 1] - hatCy
                p[i] = hatCx + dx * ct - dy * st
                p[i + 1] = hatCy + dx * st + dy * ct
                val nx = n[i]; val ny = n[i + 1]
                n[i] = nx * ct - ny * st
                n[i + 1] = nx * st + ny * ct
                i += 3
            }
            return part
        }

        // Wide curved top-hat brim
        parts.add(transformHat(
            cylinder("hat_brim", hatCx, hatCy - 0.008f, hatCy + 0.006f, 0.118f, 0.112f, 20, COAT_NAVY, PartRole.HEAD, 0f, pivotY, 0f, outlineThickness = 0.0038f)
        ))
        // Slightly flared regal crown
        parts.add(transformHat(
            cylinder("hat_crown", hatCx, hatCy, hatCy + 0.115f, 0.068f, 0.084f, 18, COAT_NAVY, PartRole.HEAD, 0f, pivotY, 0f, outlineThickness = 0.0038f)
        ))
        // Royal blue satin ribbon band
        parts.add(transformHat(
            cylinder("hat_band", hatCx, hatCy + 0.008f, hatCy + 0.036f, 0.072f, 0.076f, 18, COAT_ROYAL, PartRole.HEAD, 0f, pivotY, 0f, outlineEnabled = false)
        ))
        // Gold band trim
        parts.add(transformHat(
            cylinder("hat_gold", hatCx, hatCy + 0.006f, hatCy + 0.014f, 0.074f, 0.074f, 18, GOLD, PartRole.HEAD, 0f, pivotY, 0f, outlineEnabled = false, specStrength = 0.95f, metallic = 1.0f)
        ))
        // Glowing cyan Hydro crest gem on hat front
        parts.add(transformHat(
            ellipsoid("hat_gem", hatCx, hatCy + 0.044f, hatCz + 0.078f, 0.016f, 0.022f, 0.010f, 6, 8, HYDRO_GEM, PartRole.HEAD, 0f, pivotY, 0f, outlineEnabled = false, isUnlit = true)
        ))
        // Elegant ivory feather plume arcing upward
        parts.add(transformHat(
            taperedLock("hat_plume", hatCx - 0.05f, hatCy + 0.05f, hatCz + 0.02f, hatCx - 0.11f, hatCy + 0.17f, hatCz - 0.03f, 0.018f, 0.003f, OUTFIT_IVORY, PartRole.HEAD, pivotY)
        ))
    }

    private fun coatTailPanel(
        name: String,
        side: Float,
        color: FloatArray,
        trimColor: FloatArray,
        pivotY: Float
    ): MeshPart {
        val segs = 9
        val centers = ArrayList<FloatArray>(segs + 1)
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val x = side * (0.068f + 0.135f * u + 0.02f * sin(u * 2.5f))
            val y = 1.06f - 0.62f * u
            val z = -0.075f - 0.19f * u - 0.03f * sin(u * 2.2f)
            val r = (0.052f + 0.024f * sin(u * 2.0f) - 0.028f * u * u).coerceAtLeast(0.014f)
            centers.add(floatArrayOf(x, y, z, r))
        }
        return flattenedRibbon(name, centers, color, PartRole.COAT_TAIL, 0f, pivotY, 0f, thicknessZ = 0.24f, outlineThickness = 0.0038f)
    }

    private fun coatTailTrim(name: String, side: Float, color: FloatArray, pivotY: Float): MeshPart {
        val segs = 9
        val centers = ArrayList<FloatArray>(segs + 1)
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val x = side * (0.098f + 0.145f * u)
            val y = 1.05f - 0.62f * u
            val z = -0.070f - 0.19f * u
            centers.add(floatArrayOf(x, y, z, 0.007f))
        }
        return sweptTube(name, centers, slices = 6, color = color, role = PartRole.COAT_TAIL, px = 0f, py = pivotY, pz = 0f, outlineEnabled = false, specStrength = 0.95f, metallic = 1.0f)
    }

    private fun sweptTwinRibbon(
        name: String,
        side: Float,
        px: Float, py: Float, pz: Float,
        length: Float,
        color: FloatArray,
        role: PartRole,
        scale: Float = 1f
    ): MeshPart {
        val segs = 12
        val centers = ArrayList<FloatArray>(segs + 1)
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val x = px + side * (0.028f + 0.14f * sin(u * 1.4f) + 0.05f * u * u) * scale
            val y = py - length * u * scale
            val z = pz - (0.045f + 0.15f * sin(u * 1.6f)) * scale
            val r = (0.042f + 0.028f * sin(u * 2.1f) - 0.036f * u * u).coerceAtLeast(0.006f) * scale
            centers.add(floatArrayOf(x, y, z, r))
        }
        return sweptTube(name, centers, slices = 10, color = color, role = role, px = px, py = py, pz = pz, outlineThickness = 0.004f, specStrength = 0.48f, hairSheen = 1.0f)
    }

    private fun flattenedRibbon(
        name: String,
        centers: List<FloatArray>,
        color: FloatArray,
        role: PartRole,
        px: Float, py: Float, pz: Float,
        thicknessZ: Float,
        outlineThickness: Float
    ): MeshPart {
        val slices = 10
        val pos = ArrayList<Float>()
        val norm = ArrayList<Float>()
        val rings = ArrayList<Array<FloatArray>>(centers.size)
        for (c in centers) {
            val ring = Array(slices) { j ->
                val a = 2f * PI.toFloat() * j / slices
                val ca = cos(a); val sa = sin(a)
                floatArrayOf(c[0] + ca * c[3] * 1.35f, c[1], c[2] + sa * c[3] * thicknessZ, ca * 0.4f, 0.15f, sa)
            }
            rings.add(ring)
        }
        for (i in 0 until rings.size - 1) {
            val r0 = rings[i]; val r1 = rings[i + 1]
            for (j in 0 until slices) {
                val jn = (j + 1) % slices
                emitQuad(pos, norm, r0[j], r1[j], r1[jn], r0[jn])
            }
        }
        // Close ribbon start and tip caps
        if (centers.isNotEmpty()) {
            val cTop = centers.first()
            val cBot = centers.last()
            val topCenter = floatArrayOf(cTop[0], cTop[1], cTop[2], 0f, 1f, 0f)
            val botCenter = floatArrayOf(cBot[0], cBot[1], cBot[2], 0f, -1f, 0f)
            val rTop = rings.first(); val rBot = rings.last()
            for (j in 0 until slices) {
                val jn = (j + 1) % slices
                emitTri(pos, norm, topCenter, rTop[j], rTop[jn])
                emitTri(pos, norm, botCenter, rBot[jn], rBot[j])
            }
        }
        return MeshPart(name, pos.toFloatArray(), normalizeVecList(norm.toFloatArray()), FloatArray(0), color, null, role, px, py, pz, true, outlineThickness, specStrength = 0.22f)
    }

    private fun lathedProfile(
        name: String,
        rings: List<FloatArray>, // y, rx, rz, offsetZ
        slices: Int,
        color: FloatArray,
        role: PartRole,
        pivotY: Float,
        outlineThickness: Float = 0.004f,
        specStrength: Float = 0.18f,
        outlineEnabled: Boolean = true,
        metallic: Float = 0f
    ): MeshPart = lathedProfileAt(name, 0f, rings, slices, color, role, 0f, pivotY, 0f, outlineThickness, specStrength, outlineEnabled, metallic)

    private fun lathedProfileAt(
        name: String,
        cx: Float,
        rings: List<FloatArray>, // y, rx, rz, offsetZ
        slices: Int,
        color: FloatArray,
        role: PartRole,
        px: Float, py: Float, pz: Float,
        outlineThickness: Float = 0.004f,
        specStrength: Float = 0.18f,
        outlineEnabled: Boolean = true,
        metallic: Float = 0f
    ): MeshPart {
        val pos = ArrayList<Float>()
        val norm = ArrayList<Float>()
        val verts = ArrayList<Array<FloatArray>>(rings.size)

        for (r in rings) {
            val y = r[0]; val rx = r[1]; val rz = r[2]; val oz = r[3]
            verts.add(Array(slices) { j ->
                val a = 2f * PI.toFloat() * j / slices
                val ca = cos(a); val sa = sin(a)
                floatArrayOf(cx + ca * rx, y, oz + sa * rz, ca / rx.coerceAtLeast(1e-3f), 0.12f, sa / rz.coerceAtLeast(1e-3f))
            })
        }
        for (i in 0 until verts.size - 1) {
            val r0 = verts[i]; val r1 = verts[i + 1]
            for (j in 0 until slices) {
                val jn = (j + 1) % slices
                emitQuad(pos, norm, r1[j], r0[j], r0[jn], r1[jn])
            }
        }
        // Close bottom and top end caps so torso, capelet, legs & boots are solid from all angles
        if (rings.size >= 2) {
            val botR = rings.first(); val topR = rings.last()
            val botCenter = floatArrayOf(cx, botR[0], botR[3], 0f, -1f, 0f)
            val topCenter = floatArrayOf(cx, topR[0], topR[3], 0f, 1f, 0f)
            val vBot = verts.first(); val vTop = verts.last()
            for (j in 0 until slices) {
                val jn = (j + 1) % slices
                emitTri(pos, norm, botCenter, vBot[jn], vBot[j])
                emitTri(pos, norm, topCenter, vTop[j], vTop[jn])
            }
        }
        return MeshPart(name, pos.toFloatArray(), normalizeVecList(norm.toFloatArray()), FloatArray(0), color, null, role, px, py, pz, outlineEnabled, outlineThickness, specStrength, metallic = metallic)
    }

    private fun ellipsoid(
        name: String,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int, slices: Int,
        color: FloatArray,
        role: PartRole,
        px: Float = 0f,
        pivotY: Float = 0f,
        py: Float = pivotY,
        pz: Float = 0f,
        pivotX: Float = px,
        pivotZ: Float = pz,
        outlineEnabled: Boolean = true,
        outlineThickness: Float = 0.0042f,
        specStrength: Float = 0.16f,
        isUnlit: Boolean = false,
        chinTaper: Float = 0f,
        metallic: Float = 0f,
        hairSheen: Float = 0f
    ): MeshPart {
        val pos = ArrayList<Float>(stacks * slices * 18)
        val norm = ArrayList<Float>(stacks * slices * 18)

        fun pointAt(st: Int, sl: Int): FloatArray {
            val phi = PI.toFloat() * st / stacks
            val theta = 2f * PI.toFloat() * sl / slices
            val sp = sin(phi)
            val cp = cos(phi)
            val ct = cos(theta)
            val stt = sin(theta)
            val taper = if (chinTaper > 0f && cp < 0f) {
                1f - chinTaper * (-cp).pow(1.45f)
            } else 1f
            val nx = sp * ct; val ny = cp; val nz = sp * stt
            return floatArrayOf(
                cx + rx * nx * taper,
                cy + ry * ny,
                cz + rz * nz * taper,
                nx / rx, ny / ry, nz / rz
            )
        }

        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                emitQuad(pos, norm, pointAt(i, j), pointAt(i + 1, j), pointAt(i + 1, j + 1), pointAt(i, j + 1))
            }
        }
        return MeshPart(
            name, pos.toFloatArray(), normalizeVecList(norm.toFloatArray()), FloatArray(0),
            color, null, role, pivotX, py, pivotZ, outlineEnabled, outlineThickness, specStrength, isUnlit, metallic, hairSheen
        )
    }

    private fun cylinder(
        name: String,
        cx: Float, yBot: Float, yTop: Float,
        rBot: Float, rTop: Float,
        slices: Int,
        color: FloatArray,
        role: PartRole,
        px: Float = 0f, py: Float = 0f, pz: Float = 0f,
        outlineEnabled: Boolean = true,
        outlineThickness: Float = 0.004f,
        specStrength: Float = 0.18f,
        metallic: Float = 0f
    ): MeshPart {
        val pos = ArrayList<Float>(slices * 18)
        val norm = ArrayList<Float>(slices * 18)
        val slopeY = (rBot - rTop) / (yTop - yBot).coerceAtLeast(1e-4f)
        for (j in 0 until slices) {
            val a0 = 2f * PI.toFloat() * j / slices
            val a1 = 2f * PI.toFloat() * (j + 1) / slices
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val p00 = floatArrayOf(cx + c0 * rTop, yTop, s0 * rTop, c0, slopeY, s0)
            val p10 = floatArrayOf(cx + c0 * rBot, yBot, s0 * rBot, c0, slopeY, s0)
            val p11 = floatArrayOf(cx + c1 * rBot, yBot, s1 * rBot, c1, slopeY, s1)
            val p01 = floatArrayOf(cx + c1 * rTop, yTop, s1 * rTop, c1, slopeY, s1)
            emitQuad(pos, norm, p00, p10, p11, p01)
            emitTri(pos, norm, floatArrayOf(cx, yTop, 0f, 0f, 1f, 0f), p00, p01)
            emitTri(pos, norm, floatArrayOf(cx, yBot, 0f, 0f, -1f, 0f), p11, p10)
        }
        return MeshPart(name, pos.toFloatArray(), normalizeVecList(norm.toFloatArray()), FloatArray(0), color, null, role, px, py, pz, outlineEnabled, outlineThickness, specStrength, metallic = metallic)
    }

    private fun pleatedSkirt(
        name: String,
        yTop: Float, yBot: Float,
        rTop: Float, rBot: Float,
        pleats: Int,
        color: FloatArray,
        role: PartRole,
        pivotY: Float,
        outlineEnabled: Boolean = true,
        outlineThickness: Float = 0.004f,
        metallic: Float = 0f,
        specStrength: Float = 0.22f
    ): MeshPart {
        val slices = pleats * 3
        val pos = ArrayList<Float>(slices * 18)
        val norm = ArrayList<Float>(slices * 18)
        fun sr(base: Float, a: Float, f: Float) = base + sin(a * pleats) * 0.020f * f
        for (j in 0 until slices) {
            val a0 = 2f * PI.toFloat() * j / slices
            val a1 = 2f * PI.toFloat() * (j + 1) / slices
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val p00 = floatArrayOf(c0 * sr(rTop, a0, 0.2f), yTop, s0 * sr(rTop, a0, 0.2f), c0, 0.35f, s0)
            val p10 = floatArrayOf(c0 * sr(rBot, a0, 1.0f), yBot, s0 * sr(rBot, a0, 1.0f), c0, 0.25f, s0)
            val p11 = floatArrayOf(c1 * sr(rBot, a1, 1.0f), yBot, s1 * sr(rBot, a1, 1.0f), c1, 0.25f, s1)
            val p01 = floatArrayOf(c1 * sr(rTop, a1, 0.2f), yTop, s1 * sr(rTop, a1, 0.2f), c1, 0.35f, s1)
            emitQuad(pos, norm, p00, p10, p11, p01)
            // Solid dark underside & top cap so orbiting below the skirt never shows hollow gaps
            emitTri(pos, norm, floatArrayOf(0f, yBot + 0.015f, 0f, 0f, -1f, 0f), p11, p10)
            emitTri(pos, norm, floatArrayOf(0f, yTop, 0f, 0f, 1f, 0f), p00, p01)
        }
        return MeshPart(name, pos.toFloatArray(), normalizeVecList(norm.toFloatArray()), FloatArray(0), color, null, role, 0f, pivotY, 0f, outlineEnabled, outlineThickness, specStrength, metallic = metallic)
    }

    private fun taperedLock(
        name: String,
        sx: Float, sy: Float, sz: Float,
        ex: Float, ey: Float, ez: Float,
        rStart: Float, rEnd: Float,
        color: FloatArray, role: PartRole, pivotY: Float
    ): MeshPart = sweptTube(
        name = name,
        centers = listOf(
            floatArrayOf(sx, sy, sz, rStart),
            floatArrayOf((sx + ex) * 0.5f, (sy + ey) * 0.5f, (sz + ez) * 0.5f + 0.012f, (rStart + rEnd) * 0.56f),
            floatArrayOf(ex, ey, ez, rEnd)
        ),
        slices = 8, color = color, role = role, px = 0f, py = pivotY, pz = 0f,
        outlineThickness = 0.0036f, specStrength = 0.55f, hairSheen = 1.0f
    )

    private fun sweptTube(
        name: String,
        centers: List<FloatArray>,
        slices: Int,
        color: FloatArray,
        role: PartRole,
        px: Float, py: Float, pz: Float,
        outlineEnabled: Boolean = true,
        outlineThickness: Float = 0.004f,
        specStrength: Float = 0.20f,
        metallic: Float = 0f,
        hairSheen: Float = 0f
    ): MeshPart {
        val pos = ArrayList<Float>()
        val norm = ArrayList<Float>()
        val rings = centers.map { c ->
            Array(slices) { j ->
                val a = 2f * PI.toFloat() * j / slices
                val ca = cos(a); val sa = sin(a)
                floatArrayOf(c[0] + ca * c[3], c[1], c[2] + sa * c[3], ca, 0.12f, sa)
            }
        }
        for (i in 0 until rings.size - 1) {
            val r0 = rings[i]; val r1 = rings[i + 1]
            for (j in 0 until slices) {
                val jn = (j + 1) % slices
                emitQuad(pos, norm, r0[j], r1[j], r1[jn], r0[jn])
            }
        }
        // Close start and tip caps on all swept tubes (arms, bangs, twin-ribbons, ahoge)
        if (centers.isNotEmpty()) {
            val cTop = centers.first(); val cBot = centers.last()
            val topCenter = floatArrayOf(cTop[0], cTop[1], cTop[2], 0f, 1f, 0f)
            val botCenter = floatArrayOf(cBot[0], cBot[1], cBot[2], 0f, -1f, 0f)
            val rTop = rings.first(); val rBot = rings.last()
            for (j in 0 until slices) {
                val jn = (j + 1) % slices
                emitTri(pos, norm, topCenter, rTop[j], rTop[jn])
                emitTri(pos, norm, botCenter, rBot[jn], rBot[j])
            }
        }
        return MeshPart(name, pos.toFloatArray(), normalizeVecList(norm.toFloatArray()), FloatArray(0), color, null, role, px, py, pz, outlineEnabled, outlineThickness, specStrength, metallic = metallic, hairSheen = hairSheen)
    }

    private fun emitQuad(pos: MutableList<Float>, norm: MutableList<Float>, a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray) {
        emitTri(pos, norm, a, b, c)
        emitTri(pos, norm, a, c, d)
    }

    private fun emitTri(pos: MutableList<Float>, norm: MutableList<Float>, a: FloatArray, b: FloatArray, c: FloatArray) {
        pos.add(a[0]); pos.add(a[1]); pos.add(a[2])
        pos.add(b[0]); pos.add(b[1]); pos.add(b[2])
        pos.add(c[0]); pos.add(c[1]); pos.add(c[2])
        norm.add(a[3]); norm.add(a[4]); norm.add(a[5])
        norm.add(b[3]); norm.add(b[4]); norm.add(b[5])
        norm.add(c[3]); norm.add(c[4]); norm.add(c[5])
    }

    private fun normalizeVecList(arr: FloatArray): FloatArray {
        var i = 0
        while (i + 2 < arr.size) {
            val x = arr[i]; val y = arr[i + 1]; val z = arr[i + 2]
            val l = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
            arr[i] = x / l; arr[i + 1] = y / l; arr[i + 2] = z / l
            i += 3
        }
        return arr
    }
}
