package com.moyun.duilian.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moyun.duilian.brush.BrushType
import com.moyun.duilian.brush.GridStyle
import com.moyun.duilian.brush.InkTone
import com.moyun.duilian.brush.Sheet
import com.moyun.duilian.brush.SheetGeometry
import com.moyun.duilian.brush.StrokeData
import com.moyun.duilian.brush.TraceMode
import com.moyun.duilian.brush.WriteTarget
import com.moyun.duilian.core.PingzeChecker
import com.moyun.duilian.render.CoupletDesign
import com.moyun.duilian.render.CoupletPart
import com.moyun.duilian.render.Handwriting
import com.moyun.duilian.render.PaperStyle

/**
 * 挥毫页的状态。放在 ViewModel 里，切换页面、旋转屏幕都不会丢字。
 */
class WriteState {
    val sheets: Map<WriteTarget, Sheet> = WriteTarget.entries.associateWith { Sheet(it) }

    var target by mutableStateOf(WriteTarget.UPPER)
    var focus by mutableIntStateOf(0)
    /** null 表示还没选过，按屏幕决定：平板默认整条，手机默认逐字。 */
    var wholeView by mutableStateOf<Boolean?>(null)
    var brush by mutableStateOf(BrushType.ZHONG_KAI)  // 大楷在七言联的字格里偏粗，笔画多的字（福、春）容易糊成一团
    var inkTone by mutableStateOf(InkTone.THICK)
    var brushSize by mutableStateOf(1f)
    var inkStrength by mutableStateOf(1f)
    /** 落笔和顿笔时轻轻震一下（也遵从系统的触感反馈开关）。 */
    var haptics by mutableStateOf(true)
    var paper by mutableStateOf(PaperStyle.SAJIN)
    var grid by mutableStateOf(GridStyle.MI)
    var traceMode by mutableStateOf(TraceMode.FONT)
    var panelOpen by mutableStateOf(false)
    var sealText by mutableStateOf("墨韵")
    var strokeData by mutableStateOf<Map<Char, StrokeData>>(emptyMap())
    var strokeLoading by mutableStateOf(false)
    var strokeError by mutableStateOf<String?>(null)

    fun sheet(t: WriteTarget = target): Sheet = sheets.getValue(t)

    fun text(d: CoupletDesign, t: WriteTarget = target): String = when (t) {
        WriteTarget.UPPER -> PingzeChecker.clean(d.upper)
        WriteTarget.LOWER -> PingzeChecker.clean(d.lower)
        WriteTarget.HORIZONTAL -> PingzeChecker.clean(d.horizontal)
        WriteTarget.FU -> "福"
    }

    fun cells(d: CoupletDesign, t: WriteTarget = target): Int =
        if (t == WriteTarget.FU) 1 else sheet(t).cells(text(d, t))

    fun geometry(d: CoupletDesign, t: WriteTarget = target): SheetGeometry = SheetGeometry(t, cells(d, t), d.horizontalRtl)

    fun select(t: WriteTarget) {
        if (t == target) return
        target = t
        focus = 0
    }

    val anyInk: Boolean get() = sheets.values.any { it.hasInk }

    fun inkVersion(): Int = sheets.values.sumOf { it.version }

    /** 写过字的部件的墨迹图，每格 cellPx 像素，用于贴到门上。需在后台线程调用。 */
    fun handwriting(d: CoupletDesign, cellPx: Float): Map<CoupletPart, Handwriting> =
        WriteTarget.entries.filter { sheet(it).hasInk }.associate { t ->
            t.part to Handwriting(cells(d, t), sheet(t).renderInk(geometry(d, t), cellPx))
        }

    /** 写过字的部件与它的字数（不画图，可在主线程调用）。 */
    fun inkCells(d: CoupletDesign): Map<CoupletPart, Int> =
        WriteTarget.entries.filter { sheet(it).hasInk }.associate { t -> t.part to cells(d, t) }
}
