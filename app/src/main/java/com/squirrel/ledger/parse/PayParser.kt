package com.squirrel.ledger.parse

/** 从支付通知里抽取金额、收支方向、商户与分类。只做规则匹配，不联网。 */
object PayParser {

    data class Parsed(
        val amountCents: Long,
        val type: Int,
        val merchant: String,
        val category: String,
        val sourceName: String
    )

    val SUPPORTED: Map<String, String> = mapOf(
        "com.tencent.mm" to "微信",
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.unionpay" to "云闪付",
        "com.icbc" to "工商银行",
        "cmb.pb" to "招商银行",
        "com.ccb.longjiLife" to "建设银行"
    )

    private val amountRegexes = listOf(
        Regex("""(?:¥|￥)\s*([0-9]+(?:\.[0-9]{1,2})?)"""),
        Regex("""([0-9]+(?:\.[0-9]{1,2})?)\s*元"""),
        Regex("""金额[：:]\s*([0-9]+(?:\.[0-9]{1,2})?)"""),
        Regex("""([0-9]+(?:\.[0-9]{1,2})?)\s*[Rr][Mm][Bb]""")
    )

    private val incomeWords = listOf("到账", "收款", "入账", "收到", "退款", "退回", "返现")
    private val skipWords = listOf("验证码", "即将过期", "账单提醒", "还款提醒", "余额提醒", "立减金")

    private val merchantRegexes = listOf(
        Regex("""向(.{1,18}?)付款"""),
        Regex("""付款给(.{1,18}?)(?:[，,。\s]|$)"""),
        Regex("""在(.{1,18}?)(?:消费|付款|支付)"""),
        Regex("""商户[：:]\s*(.{1,18}?)(?:[，,。\s]|$)"""),
        Regex("""收款方[：:]\s*(.{1,18}?)(?:[，,。\s]|$)""")
    )

    private val categoryRules: List<Pair<String, List<String>>> = listOf(
        "餐饮" to listOf("餐", "饭", "食", "麦当劳", "肯德基", "星巴克", "瑞幸", "奶茶", "咖啡", "外卖", "饿了么", "美团", "烧烤", "火锅", "小吃", "面馆"),
        "交通" to listOf("地铁", "公交", "滴滴", "打车", "高铁", "火车", "加油", "停车", "共享单车", "哈啰", "青桔", "航空"),
        "购物" to listOf("超市", "便利店", "京东", "淘宝", "天猫", "拼多多", "商场", "优衣库", "服装", "数码"),
        "日用" to listOf("日用", "洗衣", "理发", "五金", "菜市场", "盒马", "永辉"),
        "娱乐" to listOf("电影", "影院", "游戏", "KTV", "演出", "门票", "健身", "会员"),
        "医疗" to listOf("医院", "药房", "药店", "诊所", "挂号", "体检"),
        "教育" to listOf("学费", "课程", "书店", "培训", "考试"),
        "住房" to listOf("房租", "物业", "水费", "电费", "燃气", "宽带"),
        "通讯" to listOf("话费", "流量", "中国移动", "中国联通", "中国电信"),
        "人情" to listOf("红包", "礼金", "随礼", "转账给")
    )

    fun parse(pkg: String, title: String, text: String): Parsed? {
        val sourceName = SUPPORTED[pkg] ?: return null
        val content = (title + " " + text).trim()
        if (content.isEmpty()) return null
        if (skipWords.any { content.contains(it) }) return null

        val amountCents = extractAmount(content) ?: return null
        if (amountCents <= 0L) return null

        val isIncome = incomeWords.any { content.contains(it) }
        val merchant = extractMerchant(content).ifBlank { title.ifBlank { sourceName } }
        val category = if (isIncome) "收入" else guessCategory(content + " " + merchant)

        return Parsed(
            amountCents = amountCents,
            type = if (isIncome) 1 else 0,
            merchant = merchant.take(20),
            category = category,
            sourceName = sourceName
        )
    }

    private fun extractAmount(content: String): Long? {
        for (regex in amountRegexes) {
            val m = regex.find(content) ?: continue
            val raw = m.groupValues[1].replace(",", "")
            val value = raw.toDoubleOrNull() ?: continue
            if (value <= 0.0 || value > 1_000_000.0) continue
            return Math.round(value * 100)
        }
        return null
    }

    private fun extractMerchant(content: String): String {
        for (regex in merchantRegexes) {
            val m = regex.find(content) ?: continue
            val name = m.groupValues[1]
                .replace("【", "")
                .replace("】", "")
                .trim()
            if (name.isNotEmpty()) return name
        }
        return ""
    }

    private fun guessCategory(content: String): String {
        for ((category, words) in categoryRules) {
            if (words.any { content.contains(it) }) return category
        }
        return "其他"
    }
}
