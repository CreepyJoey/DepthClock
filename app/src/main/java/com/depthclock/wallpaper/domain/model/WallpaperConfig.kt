package com.depthclock.wallpaper.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class WallpaperConfig(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
    val scene: SceneConfig = SceneConfig(),
    val depth: DepthConfig = DepthConfig(),
    val clock: ClockConfig = ClockConfig(),
    val style: ClockStyleConfig = ClockStyleConfig(),
    val complications: ComplicationsConfig = ComplicationsConfig(),
    val motion: MotionConfig = MotionConfig(),
    val fx: FxConfig = FxConfig(),
    val lockScreen: LockScreenConfig = LockScreenConfig()
)

@Serializable
enum class SceneSourceType {
    PROCEDURAL_SHADER,
    USER_PHOTO
}

@Serializable
enum class ShaderPreset(val displayName: String, val subtitle: String, val hasBuiltInForeground: Boolean) {
    AURORA_VEIL("Aurora Veil", "Flowing polar ribbons over alpine ridges", true),
    LIQUID_MESH("Liquid Obsidian", "Sculpted silk mesh gradient waves", false),
    DEEP_COSMOS("Deep Cosmos", "Volumetric nebula & multi-plane starfield", false),
    NEON_RINGS("Neon Horizon", "3D parallax concentric rings & horizon", true),
    MOUNTAIN_DUSK("Mountain Dusk", "Layered dusk peaks with depth occlusion", true),
    BOTANICAL_GLASS("Botanical Glass", "Frosted light prisms & foreground silhouettes", true)
}

@Serializable
data class SceneConfig(
    val sourceType: SceneSourceType = SceneSourceType.PROCEDURAL_SHADER,
    val shaderPreset: ShaderPreset = ShaderPreset.MOUNTAIN_DUSK,
    val primaryColor: Long = 0xFF0F172AL,
    val secondaryColor: Long = 0xFF1E3A8AL,
    val accentColor: Long = 0xFF38BDF8L,
    val photoAssetName: String? = null,
    val backgroundAssetName: String? = null,
    val maskAssetName: String? = null,
    val depthMapAssetName: String? = null,
    val animationSpeed: Float = 0.65f,
    val dayNightAdaptive: Boolean = true,
    val useDynamicPalette: Boolean = true
)

@Serializable
enum class ClockZLayer(val displayName: String) {
    BEHIND_SUBJECT("Behind Subject"),
    BETWEEN_LAYERS("Between Layers"),
    IN_FRONT("In Front")
}

@Serializable
data class DepthConfig(
    val clockZLayer: ClockZLayer = ClockZLayer.BEHIND_SUBJECT,
    val parallaxStrength: Float = 0.65f,
    val subjectParallaxMultiplier: Float = 1.65f,
    val clockParallaxMultiplier: Float = 0.85f,
    val displacementStrength: Float = 0.55f,
    val maskFeather: Float = 0.25f,
    val maskThreshold: Float = 0.45f,
    val enableSubjectCutout: Boolean = true
)

@Serializable
enum class ClockType(val displayName: String) {
    DIGITAL("Digital"),
    ANALOG("Analog")
}

@Serializable
enum class DigitalLayout(val displayName: String) {
    HORIZONTAL("Horizontal"),
    STACKED("Stacked"),
    EDITORIAL_GIANT("Editorial Giant"),
    MINIMAL_PILL("Minimal Pill")
}

@Serializable
enum class AnalogStyle(val displayName: String) {
    MINIMAL("Minimal"),
    CLASSIC_ROMAN("Classic Roman"),
    SKELETON_TECH("Skeleton Tech"),
    DOT_MATRIX("Dot Matrix")
}

@Serializable
data class ClockConfig(
    val enabled: Boolean = true,
    val type: ClockType = ClockType.DIGITAL,
    val digitalLayout: DigitalLayout = DigitalLayout.EDITORIAL_GIANT,
    val analogStyle: AnalogStyle = AnalogStyle.MINIMAL,
    val use24Hour: Boolean = true,
    val showLeadingZero: Boolean = true,
    val showSeconds: Boolean = false,
    val smoothAnalogSweep: Boolean = true,
    val posX: Float = 0.5f,
    val posY: Float = 0.34f,
    val scale: Float = 1.0f,
    val rotationZ: Float = 0f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f
)

@Serializable
enum class FontPreset(val displayName: String) {
    SANS_BOLD("Geometric Sans"),
    SERIF_EDITORIAL("Editorial Serif"),
    MONO_TECH("Tech Mono"),
    CONDENSED_DISPLAY("Condensed Display"),
    CUSTOM("Custom Font")
}

@Serializable
enum class ClockFillMode(val displayName: String) {
    SOLID("Solid"),
    LINEAR_GRADIENT("Gradient"),
    GLASSMORPHIC("Glass"),
    OUTLINE_ONLY("Outline"),
    GRADIENT_OUTLINE("Gradient + Stroke")
}

@Serializable
enum class ClockBlendMode(val displayName: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    ADDITIVE("Glow Add"),
    OVERLAY("Soft Light"),
    MULTIPLY("Multiply")
}

@Serializable
data class ClockStyleConfig(
    val fontPreset: FontPreset = FontPreset.SANS_BOLD,
    val customFontAssetName: String? = null,
    val customFontLabel: String? = null,
    val fontWeight: Int = 700,
    val letterSpacing: Float = -0.02f,
    val lineHeightMultiplier: Float = 0.92f,
    val fillMode: ClockFillMode = ClockFillMode.LINEAR_GRADIENT,
    val primaryColor: Long = 0xFFF8FAFC,
    val secondaryColor: Long = 0xFF93C5FD,
    val gradientAngle: Float = 135f,
    val opacity: Float = 0.95f,
    val outlineWidth: Float = 3.5f,
    val outlineColor: Long = 0xFFE2E8F0,
    val shadowDepth3d: Float = 0.35f,
    val glowIntensity: Float = 0.3f,
    val glowColor: Long = 0xFF38BDF8,
    val blendMode: ClockBlendMode = ClockBlendMode.NORMAL
)

@Serializable
enum class DateFormatStyle(val displayName: String, val pattern: String) {
    EEE_MMM_D("Mon, Dec 28", "EEE, MMM d"),
    MMMM_D("December 28", "MMMM d"),
    DD_MM_YYYY("28.12.2026", "dd.MM.yyyy"),
    DAY_ONLY("Monday", "EEEE")
}

@Serializable
enum class ComplicationsPlacement(val displayName: String) {
    BELOW_CLOCK("Below Clock"),
    ABOVE_CLOCK("Above Clock")
}

@Serializable
data class ComplicationsConfig(
    val showDate: Boolean = true,
    val dateFormat: DateFormatStyle = DateFormatStyle.EEE_MMM_D,
    val showBattery: Boolean = true,
    val showNextAlarm: Boolean = false,
    val showWeather: Boolean = true,
    val placement: ComplicationsPlacement = ComplicationsPlacement.BELOW_CLOCK,
    val scale: Float = 1.0f,
    val opacity: Float = 0.88f
)

@Serializable
data class MotionConfig(
    val enableGyroscope: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val enableLauncherSwipe: Boolean = true,
    val swipeSensitivity: Float = 0.85f,
    val enableAmbientDrift: Boolean = true,
    val ambientDriftAmount: Float = 0.35f,
    val damping: Float = 0.12f,
    val invertAxes: Boolean = false
)

@Serializable
enum class ParticleStyle(val displayName: String) {
    BOKEH("Soft Bokeh"),
    STARDUST("Stardust"),
    FIREFLIES("Fireflies"),
    SNOW("Gentle Snow")
}

@Serializable
data class FxConfig(
    val backgroundBlur: Float = 0.12f,
    val vignetteIntensity: Float = 0.35f,
    val enableParticles: Boolean = true,
    val particleStyle: ParticleStyle = ParticleStyle.STARDUST,
    val particleDensity: Float = 0.45f,
    val particleBehindSubject: Boolean = true,
    val dimming: Float = 0.08f
)

@Serializable
enum class LockScreenBehavior(val displayName: String, val description: String) {
    HIDE_CLOCK("Hide App Clock", "Fades clock on Lock Screen to avoid system clock overlap"),
    SHOW_CLOCK("Same as Home", "Keeps identical clock layout on both Home and Lock Screen"),
    CUSTOM_POSITION("Custom Position", "Moves and scales the clock independently on Lock Screen")
}

@Serializable
data class LockScreenConfig(
    val behavior: LockScreenBehavior = LockScreenBehavior.HIDE_CLOCK,
    val customPosX: Float = 0.5f,
    val customPosY: Float = 0.72f,
    val customScale: Float = 0.72f
)

@Serializable
enum class FpsMode(val displayName: String, val description: String) {
    ADAPTIVE("Adaptive Smart", "Up to 120Hz when moving, drops to 0-1fps when still"),
    LOW_POWER_30("Low Power 30Hz", "Caps at 30fps and sleeps quickly to save battery"),
    BALANCED_60("Smooth 60Hz", "Consistent 60fps while visible"),
    MAX_REFRESH("Max Refresh", "Targets full display refresh rate up to 120Hz")
}
