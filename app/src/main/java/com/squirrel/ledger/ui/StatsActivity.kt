package com.squirrel.ledger.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.squirrel.ledger.R
import com.squirrel.ledger.data.Db
import com.squirrel.ledger.util.Fmt
import java.util.Calendar

class StatsActivity : AppCompatActivity() {

    private lateinit var db: Db
    private val monthCal: Calendar = Calendar.getInstance()
    private lateinit var tvMonth: TextView
    private lateinit var tvTotal: TextView
    private lateinit var tvCount: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stats)
        db = Db.get(this)

        tvMonth = findViewById(R.id.tvMonth)
        tvTotal = findViewById(R.id.tvTotal)
        tvCount = findViewById(R.id.tvCount)
        tvEmpty = findViewById(R.id.tvEmpty)
        container = findViewById(R.id.containerBars)

        tvMonth.setOnClickListener {
            MonthPicker.show(this, monthCal) { year, month ->
                monthCal.set(year, month, 1)
                render()
            }
        }
        findViewById<TextView>(R.id.btnPrevMonth).setOnClickListener {
            monthCal.add(Calendar.MONTH, -1)
            render()
        }
        findViewById<TextView>(R.id.btnNextMonth).setOnClickListener {
            monthCal.add(Calendar.MONTH, 1)
            render()
        }
        render()
    }

    private fun render() {
        val bounds = Db.monthBounds(monthCal)
        val rows = db.query(status = 1, from = bounds[0], to = bounds[1], limit = 5000)

        var expense = 0L
        val byCategory = LinkedHashMap<String, Long>()
        for (row in rows) {
            if (row.isIncome) continue
            expense += row.amount
            byCategory[row.category] = (byCategory[row.category] ?: 0L) + row.amount
        }

        tvMonth.text = Fmt.monthLabel(monthCal)
        tvTotal.text = Fmt.money(expense)
        tvCount.text = "共 " + rows.size + " 笔记录"

        container.removeAllViews()
        val sorted = byCategory.entries.sortedByDescending { it.value }
        tvEmpty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(this)
        for ((name, cents) in sorted) {
            val item = inflater.inflate(R.layout.item_bar, container, false)
            item.findViewById<TextView>(R.id.tvName).text = name
            item.findViewById<TextView>(R.id.tvAmount).text = Fmt.money(cents)
            val percent = if (expense > 0) (cents * 100 / expense).toInt() else 0
            item.findViewById<TextView>(R.id.tvPercent).text = "$percent%"
            item.findViewById<ProgressBar>(R.id.pb).progress = percent.coerceIn(0, 100)
            container.addView(item)
        }
    }
}
