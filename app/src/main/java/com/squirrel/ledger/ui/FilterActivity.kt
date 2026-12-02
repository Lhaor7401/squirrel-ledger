package com.squirrel.ledger.ui

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.squirrel.ledger.R
import com.squirrel.ledger.data.Db
import com.squirrel.ledger.data.Txn
import com.squirrel.ledger.util.Fmt
import java.util.Calendar
import java.util.LinkedHashSet

class FilterActivity : AppCompatActivity() {

    private data class TimePreset(val label: String, val from: Long, val to: Long)
    private data class AmountPreset(val label: String, val min: Long, val max: Long)

    private lateinit var db: Db
    private lateinit var chipTime: ChipGroup
    private lateinit var chipAmount: ChipGroup
    private lateinit var chipType: ChipGroup
    private lateinit var chipCategory: ChipGroup
    private lateinit var tvSummary: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: TxnAdapter

    private val timePresets = ArrayList<TimePreset>()
    private val amountPresets = ArrayList<AmountPreset>()
    private val selectedTime = intArrayOf(1)
    private val selectedAmount = intArrayOf(0)
    private val selectedType = intArrayOf(0)          // 0 全部 1 支出 2 收入
    private val selectedCategories = LinkedHashSet<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_filter)
        db = Db.get(this)

        chipTime = findViewById(R.id.chipTime)
        chipAmount = findViewById(R.id.chipAmount)
        chipType = findViewById(R.id.chipType)
        chipCategory = findViewById(R.id.chipCategory)
        tvSummary = findViewById(R.id.tvSummary)
        tvEmpty = findViewById(R.id.tvEmpty)

        val rv = findViewById<RecyclerView>(R.id.rvResults)
        rv.layoutManager = LinearLayoutManager(this)
        adapter = TxnAdapter(
            showActions = false,
            onConfirm = {},
            onIgnore = {},
            onClick = { txn ->
                startActivity(Intent(this, AddActivity::class.java).putExtra(AddActivity.EXTRA_TXN_ID, txn.id))
            }
        )
        rv.adapter = adapter

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnReset).setOnClickListener { reset() }

        buildPresets()
        buildTimeChips()
        buildAmountChips()
        buildTypeChips()
        buildCategoryChips()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized) render()
    }

    private fun buildPresets() {
        val now = System.currentTimeMillis()
        val month = Db.monthBounds(Calendar.getInstance())
        val yearStart = Calendar.getInstance().apply {
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day = 24 * 60 * 60 * 1000L

        timePresets.clear()
        timePresets.add(TimePreset("全部时间", 0L, Long.MAX_VALUE))
        timePresets.add(TimePreset("本月", month[0], month[1]))
        timePresets.add(TimePreset("近1个月", now - 30 * day, Long.MAX_VALUE))
        timePresets.add(TimePreset("近2个月", now - 60 * day, Long.MAX_VALUE))
        timePresets.add(TimePreset("近3个月", now - 90 * day, Long.MAX_VALUE))
        timePresets.add(TimePreset("今年", yearStart, Long.MAX_VALUE))

        amountPresets.clear()
        amountPresets.add(AmountPreset("不限金额", 0L, Long.MAX_VALUE))
        amountPresets.add(AmountPreset("10元以下", 0L, 1000L))
        amountPresets.add(AmountPreset("50元以下", 0L, 5000L))
        amountPresets.add(AmountPreset("100元以下", 0L, 10000L))
        amountPresets.add(AmountPreset("100-500元", 10000L, 50000L))
        amountPresets.add(AmountPreset("500元以上", 50000L, Long.MAX_VALUE))
    }

    private fun buildTimeChips() {
        chipTime.removeAllViews()
        timePresets.forEachIndexed { index, preset ->
            val chip = makeChip(preset.label)
            chip.id = View.generateViewId()
            chip.setOnClickListener {
                selectedTime[0] = index
                render()
            }
            chipTime.addView(chip)
        }
        if (chipTime.childCount > selectedTime[0]) {
            chipTime.check(chipTime.getChildAt(selectedTime[0]).id)
        }
    }

    private fun buildAmountChips() {
        chipAmount.removeAllViews()
        amountPresets.forEachIndexed { index, preset ->
            val chip = makeChip(preset.label)
            chip.id = View.generateViewId()
            chip.setOnClickListener {
                selectedAmount[0] = index
                render()
            }
            chipAmount.addView(chip)
        }
        if (chipAmount.childCount > selectedAmount[0]) {
            chipAmount.check(chipAmount.getChildAt(selectedAmount[0]).id)
        }
    }

    private fun buildTypeChips() {
        chipType.removeAllViews()
        val labels = listOf("全部", "支出", "收入")
        labels.forEachIndexed { index, label ->
            val chip = makeChip(label)
            chip.id = View.generateViewId()
            chip.setOnClickListener {
                selectedType[0] = index
                buildCategoryChips()
                render()
            }
            chipType.addView(chip)
        }
        chipType.check(chipType.getChildAt(selectedType[0]).id)
    }

    private fun buildCategoryChips() {
        chipCategory.removeAllViews()
        val names = LinkedHashSet<String>()
        when (selectedType[0]) {
            1 -> names.addAll(resources.getStringArray(R.array.categories_expense))
            2 -> names.addAll(resources.getStringArray(R.array.categories_income))
            else -> {
                names.addAll(resources.getStringArray(R.array.categories_expense))
                names.addAll(resources.getStringArray(R.array.categories_income))
            }
        }
        val existing = LinkedHashSet(selectedCategories)
        selectedCategories.clear()
        for (name in names) {
            val chip = makeChip(name)
            chip.isChecked = existing.contains(name)
            if (chip.isChecked) selectedCategories.add(name)
            chip.setOnClickListener { c ->
                if ((c as Chip).isChecked) selectedCategories.add(name) else selectedCategories.remove(name)
                render()
            }
            chipCategory.addView(chip)
        }
    }

    private fun makeChip(text: String): Chip {
        val chip = Chip(this)
        chip.text = text
        chip.isCheckable = true
        chip.isCheckedIconVisible = false
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        chip.setEnsureMinTouchTargetSize(false)
        chip.chipMinHeight = resources.displayMetrics.density * 32
        return chip
    }

    private fun reset() {
        selectedTime[0] = 1
        selectedAmount[0] = 0
        selectedType[0] = 0
        selectedCategories.clear()
        buildTimeChips()
        buildAmountChips()
        buildTypeChips()
        buildCategoryChips()
        render()
    }

    private fun render() {
        val time = timePresets.getOrNull(selectedTime[0]) ?: timePresets[0]
        val amount = amountPresets.getOrNull(selectedAmount[0]) ?: amountPresets[0]

        val rows = db.query(status = 1, from = time.from, to = time.to, limit = 100000)
        val filtered = ArrayList<Txn>()
        var expense = 0L
        var income = 0L

        for (row in rows) {
            when (selectedType[0]) {
                1 -> if (row.isIncome) continue
                2 -> if (!row.isIncome) continue
            }
            if (row.amount < amount.min || row.amount > amount.max) continue
            if (selectedCategories.isNotEmpty() && !selectedCategories.contains(row.category)) continue
            filtered.add(row)
            if (row.isIncome) income += row.amount else expense += row.amount
        }

        adapter.submit(filtered)
        tvSummary.text = "共 ${filtered.size} 笔 · 支出 ¥${Fmt.money(expense)} · 收入 ¥${Fmt.money(income)}"
        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }
}
