package com.Lia.assistant.ui.fx

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.data.NovaOrbStyle
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion

private const val ORB_AGSL = """
uniform float time;
uniform float2 resolution;
uniform float4 coreColor;
uniform float4 rimColor;
uniform float4 haloColor;
uniform float amplitude;
uniform float2 tilt;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i + float2(0.0, 0.0)), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p *= 2.02;
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 uv = (fragCoord - 0.5 * resolution) / min(resolution.x, resolution.y);
    float d = length(uv);
    float r = 0.34 + amplitude * 0.045 * sin(time * 7.0 + uv.y * 8.0);

    float halo = exp(-max(d - r, 0.0) * 6.5) * 0.72;
    if (d > r) {
        return half4(haloColor.rgb * halo, halo);
    }

    float z = sqrt(max(r * r - d * d, 0.0));
    float3 n = normalize(float3(uv.x, uv.y, z));
    float3 lightDir = normalize(float3(-0.45 + tilt.x * 0.55, -0.45 + tilt.y * 0.55, 0.78));

    float diff = max(dot(n, lightDir), 0.0);
    float3 halfVec = normalize(lightDir + float3(0.0, 0.0, 1.0));
    float spec = pow(max(dot(n, halfVec), 0.0), 28.0);
    float fresnel = pow(1.0 - max(n.z, 0.0), 2.4);

    float2 flowUv = n.xy * 3.1 + float2(time * 0.32, -time * 0.24);
    float energy = fbm(flowUv + fbm(flowUv + time * 0.18));

    float3 base = mix(coreColor.rgb * 0.55, coreColor.rgb * 1.25, energy);
    base = base * (0.42 + 0.72 * diff) + rimColor.rgb * fresnel * 1.15 + float3(1.0) * spec * 0.65;
    base += coreColor.rgb * amplitude * 0.32;

    return half4(clamp(base, 0.0, 1.0), 1.0);
}
"""

@Composable
fun LiaOrb3D(
    state: NovaOrbState,
    style: NovaOrbStyle = NovaOrbStyle.NOVA,
    size: Dp = 180.dp,
    amplitude: Float = 0f,
    assistantName: String = AssistantBrand.NAME,
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && style == NovaOrbStyle.NOVA) {
        LiaOrb3DShader(
            state = state,
            size = size,
            amplitude = amplitude,
            assistantName = assistantName,
            modifier = modifier
        )
    } else {
        NovaOrb(
            state = state,
            style = style,
            size = size,
            amplitude = amplitude,
            assistantName = assistantName,
            modifier = modifier
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LiaOrb3DShader(
    state: NovaOrbState,
    size: Dp,
    amplitude: Float,
    assistantName: String,
    modifier: Modifier
) {
    val c = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current
    val ctx = LocalContext.current

    val (coreColor, rimColor, haloColor) = when (state) {
        NovaOrbState.IDLE -> Triple(c.lotus, Color(0xFF8B5CF6), c.lotus)
        NovaOrbState.LISTENING -> Triple(c.lagoon, Color(0xFF8B5CF6), c.lagoon)
        NovaOrbState.THINKING -> Triple(c.accent, c.lotus, c.accent)
        NovaOrbState.SPEAKING -> Triple(c.accent, c.lotus, c.accentSecondary)
        NovaOrbState.CONNECTING -> Triple(c.warning, c.accentSecondary, c.warning)
        NovaOrbState.ERROR -> Triple(c.error, c.error.copy(alpha = 0.6f), c.error)
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    val speed = when (state) {
        NovaOrbState.THINKING -> 2.1f
        NovaOrbState.SPEAKING -> 1.6f
        NovaOrbState.CONNECTING -> 2.4f
        else -> 1.0f
    }

    if (!reduced) {
        LaunchedEffect(speed) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { ns ->
                    if (lastNs != 0L) {
                        val dt = (ns - lastNs) / 1_000_000_000f
                        timeSec += dt * speed
                    }
                    lastNs = ns
                }
            }
        }

        DisposableEffect(ctx) {
            val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val nx = (event.values[0] / 9.8f).coerceIn(-1f, 1f)
                    val ny = (event.values[1] / 9.8f).coerceIn(-1f, 1f)
                    tiltX = tiltX * 0.88f + (-nx) * 0.12f
                    tiltY = tiltY * 0.88f + ny * 0.12f
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (accel != null) {
                sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                if (accel != null) sm.unregisterListener(listener)
            }
        }
    }

    val shader by remember { mutableStateOf(RuntimeShader(ORB_AGSL)) }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "$assistantName status: ${state.name.lowercase()}" }
    ) {
        shader.setFloatUniform("time", if (reduced) 0.5f else timeSec)
        shader.setFloatUniform("resolution", this.size.width, this.size.height)
        shader.setFloatUniform("coreColor", coreColor.red, coreColor.green, coreColor.blue, 1f)
        shader.setFloatUniform("rimColor", rimColor.red, rimColor.green, rimColor.blue, 1f)
        shader.setFloatUniform("haloColor", haloColor.red, haloColor.green, haloColor.blue, 1f)
        shader.setFloatUniform("amplitude", if (reduced) 0f else amplitude.coerceIn(0f, 1f))
        shader.setFloatUniform("tilt", if (reduced) 0f else tiltX, if (reduced) 0f else tiltY)
        drawRect(brush = ShaderBrush(shader))
    }
}
