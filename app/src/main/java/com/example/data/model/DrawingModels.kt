package com.example.data.model

import androidx.compose.runtime.Immutable

enum class DrawingCategory(val title: String) {
    CURSORS("Cursors"),
    TREND("Trend Lines & Channels"),
    GANN_FIB("Gann & Fibonacci"),
    SHAPES("Geometric Shapes & Brushes"),
    ANNOTATION("Annotation, Text & Icons"),
    PATTERNS("Chart & Elliott Patterns"),
    MEASUREMENT("Prediction, Measure & Volume")
}

enum class MagnetMode(val label: String) {
    OFF("Off"),
    WEAK("Weak"),
    STRONG("Strong")
}

@Immutable
data class DrawingToolDef(
    val id: String,
    val name: String,
    val category: DrawingCategory,
    val requiresTwoPoints: Boolean = true,
    val defaultColorHex: String = "#00E5FF"
)

@Immutable
data class DrawingObject(
    val id: String,
    val symbol: String,
    val toolType: String,
    val category: String,
    val label: String,
    val colorHex: String,
    val p1Time: Long,
    val p1Price: Double,
    val p2Time: Long,
    val p2Price: Double,
    val showMidline: Boolean = false,
    val locked: Boolean = false,
    val visible: Boolean = true,
    val fromAi: Boolean = false
)

object DrawingToolLibrary {
    private fun t(name: String, cat: DrawingCategory, twoPts: Boolean = true, color: String = "#00E5FF"): DrawingToolDef =
        DrawingToolDef(id = name.lowercase().replace(Regex("[^a-z0-9]+"), "_"), name = name, category = cat, requiresTwoPoints = twoPts, defaultColorHex = color)

    val ALL_TOOLS: List<DrawingToolDef> by lazy {
        buildList {
            // 1. Cursors (4)
            add(t("Crosshair", DrawingCategory.CURSORS, false))
            add(t("Dot", DrawingCategory.CURSORS, false))
            add(t("Arrow", DrawingCategory.CURSORS, false))
            add(t("Eraser", DrawingCategory.CURSORS, false, "#FF4976"))

            // 2. Trend Lines & Channels (12)
            listOf(
                "Trend Line", "Ray", "Info Line", "Extended Line", "Trend Angle",
                "Horizontal Line", "Horizontal Ray", "Vertical Line", "Cross Line",
                "Parallel Channel", "Regression Trend", "Disjoint Channel"
            ).forEach { add(t(it, DrawingCategory.TREND, !it.contains("Horizontal Line") && !it.contains("Vertical Line") && it != "Cross Line", "#00E5FF")) }

            // 3. Gann & Fibonacci Tools (23)
            listOf(
                "Fib Retracement", "Trend-Based Fib Extension", "Pitchfork", "Schiff Pitchfork",
                "Modified Schiff Pitchfork", "Inside Pitchfork", "Fib Channel", "Fib Time Zone",
                "Fib Speed Resistance Fan", "Trend-Based Fib Time", "Fib Circles", "Fib Spiral",
                "Fib Speed Resistance Arcs", "Fib Wedge", "Pitchfan", "Gann Box",
                "Gann Square Fixed", "Gann Square", "Gann Fan", "Gann Grid",
                "Fib Projection", "Reverse Fib Retracement", "Harmonic Fib Ratio"
            ).forEach { add(t(it, DrawingCategory.GANN_FIB, true, "#FFB300")) }

            // 4. Geometric Shapes & Brushes (13)
            listOf(
                "Rectangle", "Rotated Rectangle", "Brush", "Highlighter", "Path",
                "Circle", "Ellipse", "Polyline", "Triangle", "Arc", "Curve",
                "Double Curve", "Order Block Zone"
            ).forEach { add(t(it, DrawingCategory.SHAPES, true, "#9D4EDD")) }

            // 5. Annotation, Text & Stickers (22+)
            listOf(
                "Text", "Anchored Text", "Note", "Price Note", "Pin", "Table",
                "Callout", "Comment", "Price Label", "Signpost", "Flag Mark",
                "Arrow Up", "Arrow Down", "Arrow Left", "Arrow Right",
                "Image Overlay", "Bullish Icon", "Bearish Icon", "Whale Marker",
                "Liquidity Grab Pin", "BOS Tag", "CHoCH Tag"
            ).forEach { add(t(it, DrawingCategory.ANNOTATION, false, "#00C896")) }

            // 6. Chart & Elliott Wave Patterns (12)
            listOf(
                "XABCD Pattern", "Cypher Pattern", "Head and Shoulders", "ABCD Pattern",
                "Triangle Pattern", "Three Drives Pattern", "Elliott Impulse (12345)",
                "Elliott Correction (ABC)", "Elliott Triangle (ABCDE)",
                "Elliott Double Combo (WXY)", "Cyclic Lines", "Time Cycles", "Sine Line"
            ).forEach { add(t(it, DrawingCategory.PATTERNS, true, "#2962FF")) }

            // 7. Prediction, Measurement & Volume Tools (15)
            listOf(
                "Fixed Range Volume Profile", "Long Position", "Short Position",
                "Forecast", "Bars Pattern", "Ghost Feed", "Projection",
                "Anchored VWAP", "Price Range", "Date Range", "Date & Price Range",
                "Measure", "Risk/Reward Box", "Expected Move Cone", "Session Volume Profile"
            ).forEach { add(t(it, DrawingCategory.MEASUREMENT, true, "#00C896")) }

            // Extended institutional icon/sticker presets to exceed 150 total tools
            val stickers = listOf(
                "BOS", "CHoCH", "MSS", "FVG", "iFVG", "OB", "BB", "MB", "BSL", "SSL",
                "EQH", "EQL", "PDH", "PDL", "PWH", "PWL", "PMH", "PML", "NWOG", "NDOG",
                "SMT", "OTE", "POI", "HTF", "LTF", "IDM", "KZ-Asia", "KZ-LDN", "KZ-NY",
                "AMD", "PO3", "CBDR", "VI", "RDR", "TDO", "LO", "NYO", "LC", "POC",
                "VAH", "VAL", "dPOC", "nPOC", "VAL-S", "VAH-S", "HVN", "LVN", "CVD-Div",
                "OI-Spike", "OI-Flush", "Funding+", "Funding-", "Whale-Bid", "Whale-Ask",
                "Spoof", "Absorb", "Sweep", "Trap", "Gamma+", "Gamma-", "MaxPain", "CallWall",
                "PutWall", "ZeroGEX", "Vanna", "Charm", "Target", "Stop", "Breakout", "Fakeout"
            )
            stickers.forEach { s ->
                add(t("Tag: $s", DrawingCategory.ANNOTATION, false, "#00E5FF"))
            }
        }
    }
}
