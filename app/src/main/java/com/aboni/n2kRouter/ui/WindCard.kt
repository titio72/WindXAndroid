package com.aboni.n2kRouter.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aboni.marine.ui.theme.Marine
import com.aboni.marine.ui.theme.StatusTone
import com.aboni.n2kRouter.ADC_MAX
import com.aboni.n2kRouter.Data
import com.aboni.n2kRouter.IntValue
import com.aboni.n2kRouter.NO_VALUE
import com.aboni.n2kRouter.SMOOTHING_STEP
import com.aboni.n2kRouter.WindCommand
import com.aboni.n2kRouter.adcRange
import com.aboni.n2kRouter.alerts
import com.aboni.n2kRouter.percentAsFactor
import com.aboni.n2kRouter.rangeText
import com.aboni.n2kRouter.sideAngle
import com.aboni.n2kRouter.stepped
import com.aboni.n2kRouter.text
import com.aboni.n2kRouter.vaneTypeName

/** The main card: the angle sent to the bus, the dial, speed, alerts and the smoothing factors. */
@Composable
fun ColumnScope.WindCard(d: Data?, send: (WindCommand) -> Unit) {
    val wind = d?.wind?.takeIf { it.valid }
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        WindDial(
            raw = wind?.value,
            smooth = d?.windSmooth?.takeIf { wind != null && it.valid }?.value,
            output = d?.windOutput?.takeIf { wind != null && it.valid }?.value,
            ellipse = d?.ellipse?.takeIf { it.valid }?.value,
            calibration = d?.calibrationProgress?.takeIf { it.valid },
            modifier = Modifier.fillMaxSize(),
        )
        // The dial leaves the centre free (the cross hair is broken there): the speed sits in it.
        LabeledValue("AWS (kn)", d?.speed?.text(1) ?: NO_VALUE, style = Marine.type.hero, centered = true)
    }
    d?.let { alerts(it) }.orEmpty().forEach {
        Text("${StatusTone.Error.symbol} $it", style = Marine.type.body, color = Marine.colors.error)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        LabeledValue("Ellipse", d?.ellipse?.text(2) ?: NO_VALUE, Modifier.weight(1f))
        LabeledValue("Vane", d?.let { vaneTypeName(it.vaneType) } ?: NO_VALUE, Modifier.weight(1f), centered = true)
        LabeledValue("AWA (°)", d?.windOutput?.takeIf { it.valid }?.let { sideAngle(it.value) } ?: NO_VALUE,
            Modifier.weight(1f), alignEnd = true)
    }
    Stepper(
        "Speed 𝛂", d?.let { percentAsFactor(it.speedSmoothing) } ?: NO_VALUE,
        onDown = d?.let { stepped(it.speedSmoothing, -SMOOTHING_STEP, 0..100) }?.let { { send(WindCommand.SpeedSmoothing(it)) } },
        onUp = d?.let { stepped(it.speedSmoothing, SMOOTHING_STEP, 0..100) }?.let { { send(WindCommand.SpeedSmoothing(it)) } },
    )
    Spacer(Modifier.height(8.dp))
    Stepper(
        "Direction 𝛂", d?.let { percentAsFactor(it.angleSmoothing) } ?: NO_VALUE,
        onDown = d?.let { stepped(it.angleSmoothing, -SMOOTHING_STEP, 0..100) }?.let { { send(WindCommand.DirectionSmoothing(it)) } },
        onUp = d?.let { stepped(it.angleSmoothing, SMOOTHING_STEP, 0..100) }?.let { { send(WindCommand.DirectionSmoothing(it)) } },
    )
}

@Composable
fun SinBar(d: Data?) = SensorBar("Sin", d?.iSin, d?.iSinLow, d?.iSinHigh)

@Composable
fun CosBar(d: Data?) = SensorBar("Cos", d?.iCos, d?.iCosLow, d?.iCosHigh)

/**
 * Sin and cos readings against their calibrated ranges and the candidate ranges that Commit would save, with the
 * numbers above each bar.
 */
@Composable
fun CalibrationBars(d: Data?) {
    CalibrationBar("Sin", d?.iSin, d?.iSinLow, d?.iSinHigh, d?.let { adcRange(it.iSinNewLow, it.iSinNewHigh) })
    CalibrationBar("Cos", d?.iCos, d?.iCosLow, d?.iCosHigh, d?.let { adcRange(it.iCosNewLow, it.iCosNewHigh) })
}

@Composable
private fun CalibrationBar(label: String, value: IntValue?, low: IntValue?, high: IntValue?, candidate: IntRange?) {
    val current = if (low != null && high != null) adcRange(low, high) else null
    Row(Modifier.fillMaxWidth()) {
        LabeledValue("$label current", rangeText(current), Modifier.weight(1f), style = Marine.type.body)
        LabeledValue("$label proposed", rangeText(candidate), Modifier.weight(1f), style = Marine.type.body, alignEnd = true)
    }
    Bar(value, low, high, candidate)
}

@Composable
private fun SensorBar(label: String, value: IntValue?, low: IntValue?, high: IntValue?) {
    Text(label, style = Marine.type.label, color = Marine.colors.label)
    Bar(value, low, high)
}

@Composable
private fun Bar(value: IntValue?, low: IntValue?, high: IntValue?, candidate: IntRange? = null) {
    fun IntValue?.known() = this?.takeIf { it.valid }?.value?.toInt()
    RangeBar(value.known(), low.known(), high.known(), ADC_MAX, Modifier.fillMaxWidth().height(28.dp), candidate)
    Spacer(Modifier.height(4.dp))
}
