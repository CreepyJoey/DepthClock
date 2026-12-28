package com.depthclock.wallpaper.engine.gl

/**
 * OpenGL ES 3.0 GLSL shader sources for DepthClock:
 *  - Fullscreen quad vertex shader
 *  - 6 rich procedural 2.5D/3D shader scenes with background + foreground occlusion passes
 *  - User photo depth-displacement & foreground cutout shader with DoF blur
 *  - 3D perspective tilted clock quad shader with outer glow
 *  - Multi-depth atmospheric particle shader
 *  - Radial post-FX vignette shader
 */
object GlShaderPrograms {

    const val FULLSCREEN_VS = """#version 300 es
        layout(location = 0) in vec2 aPos;
        layout(location = 1) in vec2 aUv;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = vec4(aPos, 0.0, 1.0);
        }
    """

    /**
     * Renders both background (uPass == 0) and foreground cutout occlusion layer (uPass == 1)
     * for all 6 bundled procedural presets.
     */
    const val PROCEDURAL_SCENE_FS = """#version 300 es
        precision highp float;
        in vec2 vUv;
        out vec4 fragColor;

        uniform int uPreset;
        uniform int uPass; // 0 = background, 1 = foreground occlusion layer
        uniform float uTime;
        uniform vec2 uResolution;
        uniform vec2 uParallax;
        uniform vec2 uSubjectParallax;
        uniform vec3 uPrimaryColor;
        uniform vec3 uSecondaryColor;
        uniform vec3 uAccentColor;
        uniform float uDayNight; // 0.0 = night, 1.0 = day
        uniform float uBlur;
        uniform float uDimming;

        float hash21(vec2 p) {
            p = fract(p * vec2(234.34, 435.345));
            p += dot(p, p + 34.23);
            return fract(p.x * p.y);
        }

        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        float fbm(vec2 p) {
            float v = 0.0;
            float a = 0.5;
            mat2 rot = mat2(0.8, 0.6, -0.6, 0.8);
            for (int i = 0; i < 4; i++) {
                v += a * noise(p);
                p = rot * p * 2.02;
                a *= 0.5;
            }
            return v;
        }

        float ridgeHeight(float x, float seed, float freq, float amp, float base) {
            float h = 0.0;
            h += sin(x * freq + seed) * 0.45;
            h += sin(x * freq * 2.13 + seed * 1.7) * 0.28;
            h += (noise(vec2(x * freq * 1.4 + seed, seed)) - 0.5) * 0.65;
            return base + h * amp;
        }

        vec4 renderAurora(vec2 uv, float aspect) {
            if (uPass == 0) {
                vec2 p = uv + uParallax * 0.04;
                vec3 sky = mix(uPrimaryColor * 0.6, uSecondaryColor * 0.45, smoothstep(0.15, 0.95, p.y));
                // Aurora curtains
                float wave1 = sin(p.x * 4.2 + uTime * 0.55 + fbm(vec2(p.x * 2.5, uTime * 0.2)) * 2.8);
                float curtain1 = exp(-abs(p.y - 0.64 - wave1 * 0.11) * (7.5 - uBlur * 3.0));
                float wave2 = cos(p.x * 3.1 - uTime * 0.38 + fbm(vec2(p.x * 3.0 + 5.0, uTime * 0.15)) * 2.2);
                float curtain2 = exp(-abs(p.y - 0.54 - wave2 * 0.13) * (6.0 - uBlur * 2.5));
                float shimmer = 0.65 + 0.35 * noise(vec2(p.x * 16.0, uTime * 0.9));
                vec3 col = sky;
                col += uAccentColor * curtain1 * shimmer * 0.85;
                col += mix(uSecondaryColor, uAccentColor, 0.5) * curtain2 * 0.65;
                // Distant snowy ridge
                float farRidge = ridgeHeight(p.x + uParallax.x * 0.08, 1.3, 3.8, 0.13, 0.42);
                float farMask = smoothstep(farRidge + 0.008, farRidge - 0.004, p.y);
                col = mix(col, mix(uPrimaryColor, uSecondaryColor, 0.35), farMask * 0.82);
                return vec4(col, 1.0);
            } else {
                vec2 fg = uv + uSubjectParallax * 0.095;
                float peak = ridgeHeight(fg.x, 4.7, 4.4, 0.19, 0.36);
                // Prominent central peak that rises cleanly over lower part of clock
                peak += exp(-pow((fg.x - 0.52) * 3.6, 2.0)) * 0.19;
                float mask = smoothstep(peak + 0.006, peak - 0.004, fg.y);
                if (mask < 0.005) discard;
                float rim = smoothstep(0.032, 0.0, abs(fg.y - peak));
                vec3 rock = mix(uPrimaryColor * 0.42, uPrimaryColor * 0.85, smoothstep(0.0, peak, fg.y));
                rock += uAccentColor * rim * 0.45;
                return vec4(rock, mask);
            }
        }

        vec4 renderLiquidMesh(vec2 uv, float aspect) {
            if (uPass == 1) discard;
            vec2 p = (uv - 0.5) * vec2(aspect, 1.0) + uParallax * 0.08;
            float t = uTime * 0.4;
            vec2 q = vec2(fbm(p * 1.8 + vec2(t, -t * 0.5)), fbm(p * 1.8 + vec2(-t * 0.6, t * 0.8) + 4.1));
            float f = fbm(p * 2.1 + q * (1.8 - uBlur * 0.7));
            vec3 col = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.18, 0.82, f));
            col = mix(col, uAccentColor, smoothstep(0.52, 0.96, q.x * 0.6 + f * 0.5) * 0.85);
            // Silk specular ribbon highlight
            float sheen = pow(max(0.0, 1.0 - abs(f - 0.58) * 5.0), 2.0);
            col += mix(vec3(1.0), uAccentColor, 0.5) * sheen * 0.28;
            return vec4(col, 1.0);
        }

        vec4 renderDeepCosmos(vec2 uv, float aspect) {
            if (uPass == 1) discard;
            vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
            vec2 np = p + uParallax * 0.06;
            float n1 = fbm(np * 2.3 + vec2(uTime * 0.06, -uTime * 0.04));
            float n2 = fbm(np * 3.8 - vec2(uTime * 0.05, uTime * 0.07) + n1 * 1.5);
            vec3 col = uPrimaryColor * 0.6;
            col += uSecondaryColor * smoothstep(0.28, 0.88, n1) * 0.75;
            col += uAccentColor * smoothstep(0.45, 0.92, n2) * 0.62;

            // 2 parallax star planes
            for (int layer = 0; layer < 2; layer++) {
                float depth = float(layer + 1);
                vec2 sp = (p + uParallax * (0.045 * depth)) * (14.0 + depth * 12.0);
                vec2 id = floor(sp);
                vec2 gv = fract(sp) - 0.5;
                float rnd = hash21(id + depth * 17.3);
                if (rnd > 0.86) {
                    vec2 offset = vec2(fract(rnd * 31.7) - 0.5, fract(rnd * 57.3) - 0.5) * 0.65;
                    float d = length(gv - offset);
                    float twinkle = 0.55 + 0.45 * sin(uTime * (2.0 + rnd * 3.0) + rnd * 20.0);
                    float star = smoothstep(0.11, 0.01, d) * twinkle;
                    col += mix(vec3(1.0), uAccentColor, fract(rnd * 9.1)) * star * (0.65 + 0.35 * depth);
                }
            }
            return vec4(col, 1.0);
        }

        vec4 renderNeonRings(vec2 uv, float aspect) {
            vec2 centered = (uv - vec2(0.5, 0.54)) * vec2(aspect, 1.0);
            if (uPass == 0) {
                vec2 p = centered + uParallax * 0.06;
                vec3 bg = mix(uPrimaryColor, uSecondaryColor * 0.65, smoothstep(0.0, 1.0, uv.y));
                float r = length(p);
                // Concentric glowing rings in background
                float ring1 = exp(-abs(r - 0.44 - sin(uTime * 0.7) * 0.015) * (24.0 - uBlur * 10.0));
                float ring2 = exp(-abs(r - 0.31 + cos(uTime * 0.9) * 0.012) * (26.0 - uBlur * 10.0));
                bg += uAccentColor * ring1 * 0.85;
                bg += mix(uSecondaryColor, vec3(0.3, 0.85, 1.0), 0.65) * ring2 * 0.7;
                // Subtle horizon glow
                float horizon = exp(-abs(uv.y - 0.28) * 9.0);
                bg += uAccentColor * horizon * 0.35;
                return vec4(bg, 1.0);
            } else {
                // Lower foreground dark obsidian arch + neon rim overlapping bottom of clock
                vec2 fg = (uv - vec2(0.5, 0.46)) * vec2(aspect, 1.0) + uSubjectParallax * 0.10;
                float r = length(fg * vec2(1.05, 1.25));
                float archEdge = 0.37;
                float mask = smoothstep(archEdge + 0.01, archEdge - 0.008, r) * smoothstep(0.47, 0.43, uv.y + uSubjectParallax.y * 0.08);
                if (mask < 0.005) discard;
                float rim = exp(-abs(r - archEdge) * 32.0);
                vec3 darkSphere = mix(uPrimaryColor * 0.35, uSecondaryColor * 0.35, smoothstep(0.37, 0.0, r));
                darkSphere += uAccentColor * rim * 1.1;
                return vec4(darkSphere, mask * 0.96);
            }
        }

        vec4 renderMountainDusk(vec2 uv, float aspect) {
            if (uPass == 0) {
                vec2 p = uv + uParallax * 0.035;
                // Twilight sky gradient
                vec3 sky = mix(uAccentColor * 0.78, uSecondaryColor, smoothstep(0.24, 0.62, p.y));
                sky = mix(sky, uPrimaryColor, smoothstep(0.52, 0.98, p.y));
                // Warm glowing sun/moon disc behind peaks
                vec2 sunPos = vec2(0.5, 0.56) + uParallax * 0.025;
                float sunDist = length((uv - sunPos) * vec2(aspect, 1.0));
                sky += mix(uAccentColor, vec3(1.0, 0.94, 0.82), 0.6) * exp(-sunDist * 6.5) * 0.72;
                // Midground misty mountain range
                float midPeak = ridgeHeight(p.x + uParallax.x * 0.055, 2.2, 4.2, 0.14, 0.44);
                float midMask = smoothstep(midPeak + 0.007, midPeak - 0.004, p.y);
                vec3 midColor = mix(uSecondaryColor * 0.55, uPrimaryColor * 0.8, smoothstep(0.18, midPeak, p.y));
                sky = mix(sky, midColor, midMask);
                return vec4(sky, 1.0);
            } else {
                // Sharp foreground mountain silhouette overlapping lower portion of giant clock
                vec2 fg = uv + uSubjectParallax * 0.10;
                float ridge = ridgeHeight(fg.x, 7.1, 3.9, 0.16, 0.35);
                // Dramatic foreground summit right below clock center
                ridge += exp(-pow((fg.x - 0.48) * 3.4, 2.0)) * 0.21;
                ridge += exp(-pow((fg.x - 0.84) * 4.5, 2.0)) * 0.14;
                float mask = smoothstep(ridge + 0.005, ridge - 0.004, fg.y);
                if (mask < 0.005) discard;
                float rim = smoothstep(0.024, 0.0, abs(fg.y - ridge));
                vec3 silhouette = mix(uPrimaryColor * 0.28, uPrimaryColor * 0.62, smoothstep(0.0, ridge, fg.y));
                silhouette += uAccentColor * rim * 0.55;
                return vec4(silhouette, mask);
            }
        }

        vec4 renderBotanicalGlass(vec2 uv, float aspect) {
            if (uPass == 0) {
                vec2 p = uv + uParallax * 0.05;
                float n = fbm(p * 3.0 + vec2(uTime * 0.12, -uTime * 0.08));
                vec3 bg = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.1, 0.9, p.y + n * 0.25));
                // Frosted glass prism light bands
                float band = sin((p.x * 2.8 + p.y * 1.4) * 3.14 + uTime * 0.35) * 0.5 + 0.5;
                bg += uAccentColor * pow(band, 3.0) * 0.26;
                return vec4(bg, 1.0);
            } else {
                // Stylized foreground botanical leaves emerging from bottom corners & center-bottom
                vec2 fg = (uv + uSubjectParallax * 0.095);
                float leafMask = 0.0;
                // Leaf 1 (center-left rising up)
                vec2 l1 = (fg - vec2(0.32, 0.26)) * vec2(aspect, 1.0);
                float a1 = 0.35;
                vec2 r1 = mat2(cos(a1), -sin(a1), sin(a1), cos(a1)) * l1;
                float d1 = length(r1 * vec2(2.6, 1.05));
                leafMask = max(leafMask, smoothstep(0.36, 0.34, d1));
                // Leaf 2 (center-right rising up behind/over clock bottom)
                vec2 l2 = (fg - vec2(0.68, 0.28)) * vec2(aspect, 1.0);
                float a2 = -0.42;
                vec2 r2 = mat2(cos(a2), -sin(a2), sin(a2), cos(a2)) * l2;
                float d2 = length(r2 * vec2(2.4, 1.0));
                leafMask = max(leafMask, smoothstep(0.38, 0.36, d2));
                // Leaf 3 (center base)
                vec2 l3 = (fg - vec2(0.50, 0.16)) * vec2(aspect, 1.0);
                float d3 = length(l3 * vec2(1.9, 1.1));
                leafMask = max(leafMask, smoothstep(0.34, 0.32, d3));

                if (leafMask < 0.01) discard;
                float glassEdge = smoothstep(0.39, 0.32, min(d1, min(d2, d3)));
                vec3 leafCol = mix(uPrimaryColor * 0.5, uSecondaryColor * 0.85, fg.y * 1.4);
                leafCol += uAccentColor * (1.0 - glassEdge) * 0.35;
                return vec4(leafCol, leafMask * 0.94);
            }
        }

        void main() {
            float aspect = uResolution.x / max(uResolution.y, 1.0);
            vec4 col;
            if (uPreset == 0) {
                col = renderAurora(vUv, aspect);
            } else if (uPreset == 1) {
                col = renderLiquidMesh(vUv, aspect);
            } else if (uPreset == 2) {
                col = renderDeepCosmos(vUv, aspect);
            } else if (uPreset == 3) {
                col = renderNeonRings(vUv, aspect);
            } else if (uPreset == 4) {
                col = renderMountainDusk(vUv, aspect);
            } else {
                col = renderBotanicalGlass(vUv, aspect);
            }

            // Apply gentle day/night adaptive exposure & user dimming on background pass
            if (uPass == 0) {
                float exposure = mix(0.86, 1.08, uDayNight) * (1.0 - uDimming);
                col.rgb *= exposure;
            } else {
                float fgExposure = mix(0.90, 1.05, uDayNight) * (1.0 - uDimming * 0.5);
                col.rgb *= fgExposure;
            }

            fragColor = col;
        }
    """

    /**
     * Renders user photo background (uPass == 0) with continuous depth-map UV displacement
     * + optional depth-of-field blur, and foreground cutout subject (uPass == 1) with stronger parallax.
     */
    const val PHOTO_DEPTH_FS = """#version 300 es
        precision highp float;
        in vec2 vUv;
        out vec4 fragColor;

        uniform sampler2D uPhotoTex;
        uniform sampler2D uBgTex;
        uniform sampler2D uDepthTex;
        uniform sampler2D uMaskTex;

        uniform int uPass; // 0 = background, 1 = foreground subject cutout
        uniform int uUseInpaintedBg; // 1 = sample subject-removed uBgTex on Pass 0
        uniform float uPhotoAspect;
        uniform float uViewportAspect;
        uniform vec2 uParallax;
        uniform vec2 uSubjectParallax;
        uniform float uDisplacementStrength;
        uniform float uBackgroundBlur;
        uniform float uMaskThreshold;
        uniform float uMaskFeather;
        uniform float uDayNight;
        uniform float uDimming;
        uniform int uHasDepth;
        uniform int uHasMask;

        vec2 centerCropUv(vec2 uv, float overscan) {
            vec2 p = (uv - 0.5) / overscan;
            if (uPhotoAspect > uViewportAspect) {
                p.x *= uViewportAspect / uPhotoAspect;
            } else {
                p.y *= uPhotoAspect / uViewportAspect;
            }
            // Flip Y because Android Bitmap origin is top-left while OpenGL UV is bottom-left
            return vec2(p.x + 0.5, 0.5 - p.y);
        }

        vec3 sampleBlurredBg(vec2 uv, float blurRadius) {
            if (uUseInpaintedBg == 1) {
                if (blurRadius < 0.0008) return texture(uBgTex, uv).rgb;
                vec3 acc = texture(uBgTex, uv).rgb * 0.24;
                acc += texture(uBgTex, clamp(uv + vec2(blurRadius, 0.0), 0.002, 0.998)).rgb * 0.11;
                acc += texture(uBgTex, clamp(uv - vec2(blurRadius, 0.0), 0.002, 0.998)).rgb * 0.11;
                acc += texture(uBgTex, clamp(uv + vec2(0.0, blurRadius), 0.002, 0.998)).rgb * 0.11;
                acc += texture(uBgTex, clamp(uv - vec2(0.0, blurRadius), 0.002, 0.998)).rgb * 0.11;
                float d = blurRadius * 0.707;
                acc += texture(uBgTex, clamp(uv + vec2(d, d), 0.002, 0.998)).rgb * 0.08;
                acc += texture(uBgTex, clamp(uv + vec2(-d, d), 0.002, 0.998)).rgb * 0.08;
                acc += texture(uBgTex, clamp(uv + vec2(d, -d), 0.002, 0.998)).rgb * 0.08;
                acc += texture(uBgTex, clamp(uv + vec2(-d, -d), 0.002, 0.998)).rgb * 0.08;
                return acc;
            } else {
                if (blurRadius < 0.0008) return texture(uPhotoTex, uv).rgb;
                vec3 acc = texture(uPhotoTex, uv).rgb * 0.24;
                acc += texture(uPhotoTex, clamp(uv + vec2(blurRadius, 0.0), 0.002, 0.998)).rgb * 0.11;
                acc += texture(uPhotoTex, clamp(uv - vec2(blurRadius, 0.0), 0.002, 0.998)).rgb * 0.11;
                acc += texture(uPhotoTex, clamp(uv + vec2(0.0, blurRadius), 0.002, 0.998)).rgb * 0.11;
                acc += texture(uPhotoTex, clamp(uv - vec2(0.0, blurRadius), 0.002, 0.998)).rgb * 0.11;
                float d = blurRadius * 0.707;
                acc += texture(uPhotoTex, clamp(uv + vec2(d, d), 0.002, 0.998)).rgb * 0.08;
                acc += texture(uPhotoTex, clamp(uv + vec2(-d, d), 0.002, 0.998)).rgb * 0.08;
                acc += texture(uPhotoTex, clamp(uv + vec2(d, -d), 0.002, 0.998)).rgb * 0.08;
                acc += texture(uPhotoTex, clamp(uv + vec2(-d, -d), 0.002, 0.998)).rgb * 0.08;
                return acc;
            }
        }

        void main() {
            float overscan = 1.08 + uDisplacementStrength * 0.04;
            vec2 baseUv = centerCropUv(vUv, overscan);
            // Align Y shift with Bitmap top-left UV orientation
            vec2 uvParallax = vec2(uParallax.x, -uParallax.y);
            vec2 uvSubjectParallax = vec2(uSubjectParallax.x, -uSubjectParallax.y);

            if (uPass == 0) {
                float depthVal = (uHasDepth == 1) ? texture(uDepthTex, clamp(baseUv, 0.002, 0.998)).r : 0.35;
                // Gentle depth displacement on background so faces & edges never shear
                vec2 disp = (uUseInpaintedBg == 1)
                    ? vec2(0.0)
                    : uvParallax * (depthVal - 0.5) * 0.022 * uDisplacementStrength;
                vec2 shiftedUv = clamp(baseUv + disp + uvParallax * 0.016, 0.002, 0.998);
                float blurAmount = uBackgroundBlur * 0.014 * (uUseInpaintedBg == 1 ? 1.0 : (1.0 - depthVal * 0.55));
                vec3 rgb = sampleBlurredBg(shiftedUv, blurAmount);
                float exposure = mix(0.86, 1.06, uDayNight) * (1.0 - uDimming);
                fragColor = vec4(rgb * exposure, 1.0);
            } else {
                if (uHasMask == 0) discard;
                // Rigid foreground plane moves smoothly ahead of background + clock with zero double-exposure
                vec2 fgUv = clamp(baseUv + uvSubjectParallax * 0.024, 0.002, 0.998);
                float rawMask = texture(uMaskTex, fgUv).r;
                float feather = max(0.015, uMaskFeather * 0.22);
                float alpha = smoothstep(uMaskThreshold - feather, uMaskThreshold + feather, rawMask);
                if (alpha < 0.01) discard;
                vec3 rgb = texture(uPhotoTex, fgUv).rgb;
                float exposure = mix(0.92, 1.04, uDayNight) * (1.0 - uDimming * 0.45);
                fragColor = vec4(rgb * exposure, alpha);
            }
        }
    """

    /**
     * 3D perspective-projected clock & complications quad.
     */
    const val CLOCK_QUAD_VS = """#version 300 es
        layout(location = 0) in vec2 aPos;
        layout(location = 1) in vec2 aUv;
        uniform mat4 uMvpMatrix;
        out vec2 vUv;
        void main() {
            vUv = vec2(aUv.x, 1.0 - aUv.y);
            gl_Position = uMvpMatrix * vec4(aPos, 0.0, 1.0);
        }
    """

    const val CLOCK_QUAD_FS = """#version 300 es
        precision highp float;
        in vec2 vUv;
        out vec4 fragColor;

        uniform sampler2D uClockTex;
        uniform float uOpacity;
        uniform float uGlowIntensity;
        uniform vec3 uGlowColor;

        void main() {
            vec4 tex = texture(uClockTex, vUv);
            vec4 outCol = tex;

            if (uGlowIntensity > 0.01) {
                float r = 0.008 * (0.6 + uGlowIntensity);
                float halo = 0.0;
                halo += texture(uClockTex, clamp(vUv + vec2(r, 0.0), 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv - vec2(r, 0.0), 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv + vec2(0.0, r), 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv - vec2(0.0, r), 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv + vec2(r, r) * 0.7, 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv + vec2(-r, r) * 0.7, 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv + vec2(r, -r) * 0.7, 0.0, 1.0)).a;
                halo += texture(uClockTex, clamp(vUv + vec2(-r, -r) * 0.7, 0.0, 1.0)).a;
                halo = (halo / 8.0) * uGlowIntensity * 0.85;
                vec3 glowRgb = uGlowColor * halo;
                outCol.rgb = outCol.rgb + glowRgb * (1.0 - outCol.a * 0.55);
                outCol.a = max(outCol.a, halo * 0.9);
            }

            outCol.a *= uOpacity;
            if (outCol.a < 0.003) discard;
            fragColor = outCol;
        }
    """

    const val PARTICLE_VS = """#version 300 es
        layout(location = 0) in vec2 aPos;
        layout(location = 1) in float aDepth;
        layout(location = 2) in float aSize;
        layout(location = 3) in float aAlpha;
        out float vAlpha;
        out float vDepth;
        void main() {
            vAlpha = aAlpha;
            vDepth = aDepth;
            gl_Position = vec4(aPos, 0.0, 1.0);
            gl_PointSize = aSize;
        }
    """

    const val PARTICLE_FS = """#version 300 es
        precision mediump float;
        in float vAlpha;
        in float vDepth;
        out vec4 fragColor;
        uniform vec3 uColor;
        uniform int uSoftBokeh;
        void main() {
            vec2 c = gl_PointCoord - 0.5;
            float d = length(c);
            if (d > 0.5) discard;
            float shape = (uSoftBokeh == 1)
                ? smoothstep(0.5, 0.18, d) * (0.65 + 0.35 * smoothstep(0.22, 0.44, d))
                : smoothstep(0.5, 0.02, d);
            vec3 tint = mix(vec3(1.0), uColor, 0.45 + 0.35 * vDepth);
            fragColor = vec4(tint, shape * vAlpha);
        }
    """

    const val VIGNETTE_FS = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        out vec4 fragColor;
        uniform float uVignette;
        void main() {
            vec2 p = vUv - 0.5;
            float d = length(p * vec2(1.0, 1.15));
            float vig = smoothstep(0.35, 0.92, d) * uVignette * 0.78;
            fragColor = vec4(0.0, 0.0, 0.0, vig);
        }
    """
}
