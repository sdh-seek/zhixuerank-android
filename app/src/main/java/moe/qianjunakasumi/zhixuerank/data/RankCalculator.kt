package moe.qianjunakasumi.zhixuerank.data

/**
 * 排名换算：完全移植自 ZhiXueRank 的 main.js calc()
 *
 * 原逻辑（见 https://github.com/qianjunakasumi/ZhiXueRank/blob/main/main.js#L44-L78）：
 * 智学网接口 getSubjectDiagnosis 返回的 myRank 是「百分位 org」而非名次，
 * 把 i = 1..total 映射成 100/(total-1)*(i-1) 的均匀刻度，
 * 找与百分位最接近的那一档作为名次。
 */
object RankCalculator {

    /**
     * @param percentage 智学网返回的百分位（0–100，org）
     * @param total      参与人数（statTotalNum）
     * @return 估算名次；无有效数据时返回 -1
     */
    fun fromPercentage(percentage: Double, total: Int): Int {
        if (total <= 1) return -1

        var finalRank = -1
        var minDelta = Double.MAX_VALUE

        for (i in 1..total) {
            val delta = kotlin.math.abs(percentage - 100.0 / (total - 1) * (i - 1))
            if (delta < minDelta) {
                finalRank = i
                minDelta = delta
            } else {
                break
            }
        }
        return finalRank
    }

    /**
     * 更准的版本：若平台给了班级/年段平均分与标准差，用正态 CDF 反推分位。
     * 智学网部分页面会给 avgScore / stdScore，拿到就用这个。
     *
     * @param myScore 我的分数
     * @param mean    群体平均分
     * @param sd      群体标准差
     * @param total   总人数
     */
    fun fromNormalDistribution(myScore: Double, mean: Double, sd: Double, total: Int): Int {
        if (sd <= 0.0 || total <= 0) return -1
        val z = (myScore - mean) / sd
        // 名次 = 高于我的比例 × 总人数 + 1
        val aboveRatio = 1.0 - normCdf(z)
        return (aboveRatio * total).toInt().coerceIn(1, total) + 1
    }

    /** 标准正态累积分布，用 Abramowitz-Stegun 7.1.26 近似，误差 < 1.5e-7 */
    private fun normCdf(x: Double): Double {
        val t = 1.0 / (1.0 + 0.2316419 * kotlin.math.abs(x))
        val poly = t * (0.319381530 +
                t * (-0.356563782 +
                        t * (1.781477937 +
                                t * (-1.821255978 + t * 1.330274429))))
        val pdf = 0.3989422804 * kotlin.math.exp(-x * x / 2.0)
        val p = 1.0 - pdf * poly
        return if (x >= 0) p else 1.0 - p
    }
}
