package com.squirrel.ledger.ui

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.squirrel.ledger.R
import com.squirrel.ledger.data.Db
import com.squirrel.ledger.data.Txn
import java.util.Locale

class AddActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TXN_ID = "txn_id"
    }

    private lateinit var db: Db
    private lateinit var etAmount: EditText
    private lateinit var etMerchant: EditText
    private lateinit var etNote: EditText
    private lateinit var spCategory: Spinner
    private lateinit var tgType: MaterialButtonToggleGroup
    private lateinit var btnDelete: MaterialButton
    private lateinit var tvTitle: TextView

    private var editing: Txn? = null
    private var currentType: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add)
        db = Db.get(this)

        etAmount = findViewById(R.id.etAmount)
        etMerchant = findViewById(R.id.etMerchant)
        etNote = findViewById(R.id.etNote)
        spCategory = findViewById(R.id.spCategory)
        tgType = findViewById(R.id.tgType)
        btnDelete = findViewById(R.id.btnDelete)
        tvTitle = findViewById(R.id.tvTitle)

        val id = intent.getLongExtra(EXTRA_TXN_ID, 0L)
        if (id > 0L) {
            db.get(id)?.let { txn ->
                editing = txn
                tvTitle.text = if (txn.isPending) "确认这笔账" else "修改这笔账"
                btnDelete.visibility = View.VISIBLE
                etAmount.setText(String.format(Locale.US, "%.2f", txn.amount / 100.0))
                etMerchant.setText(txn.merchant)
                etNote.setText(txn.note)
                currentType = txn.type
                tgType.check(if (txn.type == 1) R.id.btnIncome else R.id.btnExpense)
                buildCategories(txn.type, txn.category)
            }
        } else {
            buildCategories(0, null)
        }

        tgType.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newType = if (checkedId == R.id.btnIncome) 1 else 0
            if (newType != currentType) {
                currentType = newType
                buildCategories(newType, null)
            }
        }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { save() }
        btnDelete.setOnClickListener { delete() }
    }

    private fun buildCategories(type: Int, selected: String?) {
        val arrayRes = if (type == 1) R.array.categories_income else R.array.categories_expense
        val names = resources.getStringArray(arrayRes)
        spCategory.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, names.toList()
        )
        if (selected != null) {
            val index = names.indexOf(selected)
            if (index >= 0) spCategory.setSelection(index)
        }
    }

    private fun save() {
        val value = etAmount.text.toString().trim().toDoubleOrNull()
        if (value == null || value <= 0.0) {
            Toast.makeText(this, "请输入有效金额", Toast.LENGTH_SHORT).show()
            return
        }
        val cents = Math.round(value * 100)
        val type = if (tgType.checkedButtonId == R.id.btnIncome) 1 else 0
        val category = spCategory.selectedItem?.toString().orEmpty().ifBlank { "其他" }
        val merchant = etMerchant.text.toString().trim()
            .ifBlank { if (type == 1) "收入" else "支出" }
        val note = etNote.text.toString().trim()

        val base = editing
        if (base != null) {
            db.update(
                base.copy(
                    amount = cents,
                    type = type,
                    category = category,
                    merchant = merchant,
                    note = note,
                    status = 1
                )
            )
        } else {
            db.insert(
                Txn(
                    amount = cents,
                    type = type,
                    category = category,
                    merchant = merchant,
                    source = "手动",
                    note = note,
                    time = System.currentTimeMillis(),
                    status = 1
                )
            )
        }
        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun delete() {
        editing?.let {
            db.delete(it.id)
            Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
