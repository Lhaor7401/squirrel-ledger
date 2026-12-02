package com.squirrel.ledger.data

/** 一笔账。金额统一用「分」存，避免浮点误差。 */
data class Txn(
    val id: Long = 0L,
    val amount: Long,            // 单位：分
    val type: Int,               // 0=支出 1=收入
    val category: String,
    val merchant: String,
    val source: String,          // 微信 / 支付宝 / 云闪付 / 手动
    val note: String,
    val time: Long,              // 毫秒
    val status: Int,             // 0=待确认 1=已入账
    val raw: String = ""
) {
    val isIncome: Boolean get() = type == 1
    val isPending: Boolean get() = status == 0
}
