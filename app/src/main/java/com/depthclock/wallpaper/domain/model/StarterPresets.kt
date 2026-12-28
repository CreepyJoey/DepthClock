package com.depthclock.wallpaper.domain.model

object StarterPresets {
    fun all(): List<WallpaperConfig> = listOf(
        mountainDusk(),
        auroraVeil(),
        neonHorizon(),
        liquidObsidian(),
        deepCosmos(),
        botanicalGlass()
    )

    fun mountainDusk() = WallpaperConfig(
        id = "starter_mountain_dusk",
        name = "Mountain Dusk",
        isBuiltIn = true,
        scene = SceneConfig(
            sourceType = SceneSourceType.PROCEDURAL_SHADER,
            shaderPreset = ShaderPreset.MOUNTAIN_DUSK,
            primaryColor = 0xFF0B1026L,
            secondaryColor = 0xFF2B3568L,
            accentColor = 0xFFF59E0BL,
            animationSpeed = 0.45f
        ),
        depth = DepthConfig(
            clockZLayer = ClockZLayer.BEHIND_SUBJECT,
            parallaxStrength = 0.72f,
            subjectParallaxMultiplier = 1.8f,
            clockParallaxMultiplier = 0.75f
        ),
        clock = ClockConfig(
            type = ClockType.DIGITAL,
            digitalLayout = DigitalLayout.EDITORIAL_GIANT,
            posX = 0.5f,
            posY = 0.38f,
            scale = 1.15f
        ),
        style = ClockStyleConfig(
            fontPreset = FontPreset.CONDENSED_DISPLAY,
            fontWeight = 800,
            fillMode = ClockFillMode.LINEAR_GRADIENT,
            primaryColor = 0xFFFFF7EDL,
            secondaryColor = 0xFFFDBA74L,
            gradientAngle = 180f,
            shadowDepth3d = 0.4f,
            glowIntensity = 0.35f,
            glowColor = 0xFFF59E0BL
        ),
        fx = FxConfig(
            backgroundBlur = 0.08f,
            vignetteIntensity = 0.38f,
            enableParticles = true,
            particleStyle = ParticleStyle.STARDUST,
            particleDensity = 0.4f
        )
    )

    fun auroraVeil() = WallpaperConfig(
        id = "starter_aurora_veil",
        name = "Aurora Veil",
        isBuiltIn = true,
        scene = SceneConfig(
            sourceType = SceneSourceType.PROCEDURAL_SHADER,
            shaderPreset = ShaderPreset.AURORA_VEIL,
            primaryColor = 0xFF040D1AL,
            secondaryColor = 0xFF0F766EL,
            accentColor = 0xFF34D399L,
            animationSpeed = 0.7f
        ),
        depth = DepthConfig(
            clockZLayer = ClockZLayer.BEHIND_SUBJECT,
            parallaxStrength = 0.68f,
            subjectParallaxMultiplier = 1.75f,
            clockParallaxMultiplier = 0.8f
        ),
        clock = ClockConfig(
            type = ClockType.DIGITAL,
            digitalLayout = DigitalLayout.STACKED,
            posX = 0.5f,
            posY = 0.34f,
            scale = 1.08f
        ),
        style = ClockStyleConfig(
            fontPreset = FontPreset.SANS_BOLD,
            fontWeight = 700,
            fillMode = ClockFillMode.GLASSMORPHIC,
            primaryColor = 0xFFECFEFFL,
            secondaryColor = 0xFF6EE7B7L,
            outlineWidth = 2.5f,
            outlineColor = 0x99A7F3D0L,
            shadowDepth3d = 0.3f,
            glowIntensity = 0.45f,
            glowColor = 0xFF2DD4BFL
        ),
        fx = FxConfig(
            backgroundBlur = 0.1f,
            vignetteIntensity = 0.32f,
            enableParticles = true,
            particleStyle = ParticleStyle.SNOW,
            particleDensity = 0.5f
        )
    )

    fun neonHorizon() = WallpaperConfig(
        id = "starter_neon_rings",
        name = "Neon Horizon",
        isBuiltIn = true,
        scene = SceneConfig(
            sourceType = SceneSourceType.PROCEDURAL_SHADER,
            shaderPreset = ShaderPreset.NEON_RINGS,
            primaryColor = 0xFF090418L,
            secondaryColor = 0xFF4C1D95L,
            accentColor = 0xFFF43F5EL,
            animationSpeed = 0.85f
        ),
        depth = DepthConfig(
            clockZLayer = ClockZLayer.BETWEEN_LAYERS,
            parallaxStrength = 0.8f,
            subjectParallaxMultiplier = 1.9f,
            clockParallaxMultiplier = 0.9f
        ),
        clock = ClockConfig(
            type = ClockType.ANALOG,
            analogStyle = AnalogStyle.SKELETON_TECH,
            showSeconds = true,
            smoothAnalogSweep = true,
            posX = 0.5f,
            posY = 0.37f,
            scale = 1.05f,
            tiltX = 8f,
            tiltY = -5f
        ),
        style = ClockStyleConfig(
            fontPreset = FontPreset.MONO_TECH,
            fillMode = ClockFillMode.GRADIENT_OUTLINE,
            primaryColor = 0xFFFDF2F8L,
            secondaryColor = 0xFFFB7185L,
            outlineColor = 0xFF38BDF8L,
            glowIntensity = 0.6f,
            glowColor = 0xFFF43F5EL,
            blendMode = ClockBlendMode.SCREEN
        ),
        fx = FxConfig(
            backgroundBlur = 0.05f,
            vignetteIntensity = 0.45f,
            enableParticles = true,
            particleStyle = ParticleStyle.BOKEH,
            particleDensity = 0.42f
        )
    )

    fun liquidObsidian() = WallpaperConfig(
        id = "starter_liquid_mesh",
        name = "Liquid Obsidian",
        isBuiltIn = true,
        scene = SceneConfig(
            sourceType = SceneSourceType.PROCEDURAL_SHADER,
            shaderPreset = ShaderPreset.LIQUID_MESH,
            primaryColor = 0xFF07090FL,
            secondaryColor = 0xFF1D4ED8L,
            accentColor = 0xFFA855F7L,
            animationSpeed = 0.55f
        ),
        depth = DepthConfig(
            clockZLayer = ClockZLayer.BETWEEN_LAYERS,
            parallaxStrength = 0.65f,
            clockParallaxMultiplier = 1.15f
        ),
        clock = ClockConfig(
            type = ClockType.DIGITAL,
            digitalLayout = DigitalLayout.HORIZONTAL,
            posX = 0.5f,
            posY = 0.32f,
            scale = 1.05f,
            tiltX = 6f
        ),
        style = ClockStyleConfig(
            fontPreset = FontPreset.SERIF_EDITORIAL,
            fontWeight = 600,
            letterSpacing = 0.04f,
            fillMode = ClockFillMode.LINEAR_GRADIENT,
            primaryColor = 0xFFFFFFFFL,
            secondaryColor = 0xFFC4B5FDL,
            shadowDepth3d = 0.5f,
            glowIntensity = 0.32f,
            glowColor = 0xFF818CF8L
        ),
        fx = FxConfig(
            backgroundBlur = 0.14f,
            vignetteIntensity = 0.3f,
            enableParticles = true,
            particleStyle = ParticleStyle.BOKEH,
            particleDensity = 0.3f
        )
    )

    fun deepCosmos() = WallpaperConfig(
        id = "starter_deep_cosmos",
        name = "Deep Cosmos",
        isBuiltIn = true,
        scene = SceneConfig(
            sourceType = SceneSourceType.PROCEDURAL_SHADER,
            shaderPreset = ShaderPreset.DEEP_COSMOS,
            primaryColor = 0xFF030511L,
            secondaryColor = 0xFF1E1B4BL,
            accentColor = 0xFF38BDF8L,
            animationSpeed = 0.5f
        ),
        depth = DepthConfig(
            clockZLayer = ClockZLayer.BETWEEN_LAYERS,
            parallaxStrength = 0.78f,
            clockParallaxMultiplier = 1.0f
        ),
        clock = ClockConfig(
            type = ClockType.ANALOG,
            analogStyle = AnalogStyle.CLASSIC_ROMAN,
            showSeconds = true,
            posX = 0.5f,
            posY = 0.36f,
            scale = 1.0f
        ),
        style = ClockStyleConfig(
            fontPreset = FontPreset.SERIF_EDITORIAL,
            fillMode = ClockFillMode.SOLID,
            primaryColor = 0xFFF1F5F9L,
            secondaryColor = 0xFF38BDF8L,
            shadowDepth3d = 0.25f,
            glowIntensity = 0.4f,
            glowColor = 0xFF38BDF8L
        ),
        fx = FxConfig(
            backgroundBlur = 0.04f,
            vignetteIntensity = 0.42f,
            enableParticles = true,
            particleStyle = ParticleStyle.STARDUST,
            particleDensity = 0.65f
        )
    )

    fun botanicalGlass() = WallpaperConfig(
        id = "starter_botanical_glass",
        name = "Botanical Glass",
        isBuiltIn = true,
        scene = SceneConfig(
            sourceType = SceneSourceType.PROCEDURAL_SHADER,
            shaderPreset = ShaderPreset.BOTANICAL_GLASS,
            primaryColor = 0xFF071A14L,
            secondaryColor = 0xFF14532DL,
            accentColor = 0xFF86EFACL,
            animationSpeed = 0.4f
        ),
        depth = DepthConfig(
            clockZLayer = ClockZLayer.BEHIND_SUBJECT,
            parallaxStrength = 0.7f,
            subjectParallaxMultiplier = 1.85f,
            clockParallaxMultiplier = 0.7f
        ),
        clock = ClockConfig(
            type = ClockType.DIGITAL,
            digitalLayout = DigitalLayout.MINIMAL_PILL,
            posX = 0.5f,
            posY = 0.35f,
            scale = 1.0f
        ),
        style = ClockStyleConfig(
            fontPreset = FontPreset.SANS_BOLD,
            fontWeight = 700,
            fillMode = ClockFillMode.GLASSMORPHIC,
            primaryColor = 0xFFF0FDF4L,
            secondaryColor = 0xFFBBF7D0L,
            outlineWidth = 2.0f,
            outlineColor = 0x80DCFCE7L,
            shadowDepth3d = 0.35f,
            glowIntensity = 0.25f,
            glowColor = 0xFF4ADE80L
        ),
        fx = FxConfig(
            backgroundBlur = 0.16f,
            vignetteIntensity = 0.34f,
            enableParticles = true,
            particleStyle = ParticleStyle.FIREFLIES,
            particleDensity = 0.4f
        )
    )
}
