package io.github.waadarsh.expressivecharts

/** One histogram bin covering [from, to). The last bin also includes [to]. */
public data class HistogramBin(val from: Float, val to: Float, val count: Int)

/** Five-number summary with 1.5 x IQR whiskers. */
public data class BoxStats(
    val whiskerLow: Float,
    val q1: Float,
    val median: Float,
    val q3: Float,
    val whiskerHigh: Float,
    val outliers: List<Float> = emptyList(),
) {
    public companion object {
        /** Computes the summary of [samples] (linear-interpolated quartiles), or null if empty. */
        public fun from(samples: List<Float>): BoxStats? {
            val s = samples.filter { it.isFinite() }.sorted()
            if (s.isEmpty()) return null
            fun quantile(p: Float): Float {
                val pos = p * (s.size - 1)
                val i = pos.toInt()
                val next = s[(i + 1).coerceAtMost(s.size - 1)]
                return s[i] + (next - s[i]) * (pos - i)
            }
            val q1 = quantile(0.25f)
            val q3 = quantile(0.75f)
            val reach = (q3 - q1) * 1.5f
            val inside = s.filter { it >= q1 - reach && it <= q3 + reach }
            return BoxStats(
                whiskerLow = inside.first(),
                q1 = q1,
                median = quantile(0.5f),
                q3 = q3,
                whiskerHigh = inside.last(),
                outliers = s.filter { it < q1 - reach || it > q3 + reach },
            )
        }
    }
}
