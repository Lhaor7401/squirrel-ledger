package com.squirrel.ledger.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.squirrel.ledger.R
import com.squirrel.ledger.data.Txn
import com.squirrel.ledger.util.Fmt

class TxnAdapter(
    private val showActions: Boolean,
    private val onConfirm: (Txn) -> Unit,
    private val onIgnore: (Txn) -> Unit,
    private val onClick: (Txn) -> Unit
) : RecyclerView.Adapter<TxnAdapter.VH>() {

    private var items: List<Txn> = emptyList()

    fun submit(list: List<Txn>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_txn, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val icon: TextView = itemView.findViewById(R.id.tvIcon)
        private val merchant: TextView = itemView.findViewById(R.id.tvMerchant)
        private val sub: TextView = itemView.findViewById(R.id.tvSub)
        private val amount: TextView = itemView.findViewById(R.id.tvAmount)
        private val actions: View = itemView.findViewById(R.id.actions)
        private val confirm: TextView = itemView.findViewById(R.id.tvConfirm)
        private val ignore: TextView = itemView.findViewById(R.id.tvIgnore)

        fun bind(txn: Txn) {
            val context = itemView.context
            icon.text = iconOf(txn.category)
            merchant.text = txn.merchant.ifBlank { txn.category }
            sub.text = listOf(txn.category, txn.source, Fmt.time(txn.time))
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            amount.text = Fmt.signedMoney(txn.amount, txn.isIncome)
            amount.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (txn.isIncome) R.color.income else R.color.expense
                )
            )
            actions.visibility = if (showActions) View.VISIBLE else View.GONE
            confirm.setOnClickListener { onConfirm(txn) }
            ignore.setOnClickListener { onIgnore(txn) }
            itemView.setOnClickListener { onClick(txn) }
        }
    }

    private fun iconOf(category: String): String = when (category) {
        "餐饮" -> "🍜"
        "交通" -> "🚇"
        "购物" -> "🛍"
        "日用" -> "🧴"
        "娱乐" -> "🎬"
        "医疗" -> "💊"
        "教育" -> "📚"
        "住房" -> "🏠"
        "通讯" -> "📱"
        "人情" -> "🎁"
        "工资", "收入" -> "💰"
        "奖金" -> "🏆"
        "兼职" -> "💼"
        "理财" -> "📈"
        "退款" -> "↩️"
        else -> "🧾"
    }
}
