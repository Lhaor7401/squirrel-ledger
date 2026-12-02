package com.squirrel.ledger.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.squirrel.ledger.R
import com.squirrel.ledger.data.Db
import com.squirrel.ledger.data.Txn
import com.squirrel.ledger.util.Fmt
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var db: Db
    private val monthCal: Calendar = Calendar.getInstance()

    private lateinit var tvMonth: TextView
    private lateinit var tvExpense: TextView
    private lateinit var tvIncome: TextView
    private lateinit var tvBalance: TextView
    private lateinit var tvBanner: TextView
    private lateinit var tvPendingEmpty: TextView
    private lateinit var tvRecentEmpty: TextView
    private lateinit var rvPending: RecyclerView
    private lateinit var rvRecent: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        db = Db.get(this)
        bindViews()
        setupLists()
        askNotificationPermission()
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (::db.isInitialized) refresh()
    }

    private fun bindViews() {
        tvMonth = findViewById(R.id.tvMonth)
        tvExpense = findViewById(R.id.tvExpense)
        tvIncome = findViewById(R.id.tvIncome)
        tvBalance = findViewById(R.id.tvBalance)
        tvBanner = findViewById(R.id.tvBanner)
        tvPendingEmpty = findViewById(R.id.tvPendingEmpty)
        tvRecentEmpty = findViewById(R.id.tvRecentEmpty)
        rvPending = findViewById(R.id.rvPending)
        rvRecent = findViewById(R.id.rvRecent)

        findViewById<TextView>(R.id.btnPrev).setOnClickListener {
            monthCal.add(Calendar.MONTH, -1)
            refresh()
        }
        findViewById<TextView>(R.id.btnNext).setOnClickListener {
            monthCal.add(Calendar.MONTH, 1)
            refresh()
        }
        tvMonth.setOnClickListener {
            MonthPicker.show(this, monthCal) { year, month ->
                monthCal.set(year, month, 1)
                refresh()
            }
        }
        tvBanner.setOnClickListener { openNotificationAccess() }
        findViewById<View>(R.id.btnAdd).setOnClickListener {
            startActivity(Intent(this, AddActivity::class.java))
        }
        findViewById<View>(R.id.btnStats).setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
        }
        findViewById<View>(R.id.tvFilter).setOnClickListener {
            startActivity(Intent(this, FilterActivity::class.java))
        }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun setupLists() {
        rvPending.layoutManager = LinearLayoutManager(this)
        rvRecent.layoutManager = LinearLayoutManager(this)
        rvPending.adapter = TxnAdapter(
            showActions = true,
            onConfirm = { confirm(it) },
            onIgnore = { ignore(it) },
            onClick = { open(it) }
        )
        rvRecent.adapter = TxnAdapter(
            showActions = false,
            onConfirm = {},
            onIgnore = {},
            onClick = { open(it) }
        )
    }

    private fun refresh() {
        val bounds = Db.monthBounds(monthCal)
        val (expense, income) = db.totals(bounds[0], bounds[1])

        tvMonth.text = Fmt.monthLabel(monthCal)
        tvExpense.text = Fmt.money(expense)
        tvIncome.text = "+" + Fmt.money(income)
        tvBalance.text = Fmt.money(income - expense)

        val pending = db.query(status = 0, limit = 200)
        (rvPending.adapter as TxnAdapter).submit(pending)
        tvPendingEmpty.visibility = if (pending.isEmpty()) View.VISIBLE else View.GONE

        val recent = db.query(status = 1, from = bounds[0], to = bounds[1], limit = 100)
        (rvRecent.adapter as TxnAdapter).submit(recent)
        tvRecentEmpty.visibility = if (recent.isEmpty()) View.VISIBLE else View.GONE

        val listenerEnabled = NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
        tvBanner.visibility = if (listenerEnabled) View.GONE else View.VISIBLE
    }

    private fun confirm(txn: Txn) {
        db.setStatus(txn.id, 1)
        Toast.makeText(this, "已入账", Toast.LENGTH_SHORT).show()
        refresh()
    }

    private fun ignore(txn: Txn) {
        db.delete(txn.id)
        refresh()
    }

    private fun open(txn: Txn) {
        startActivity(
            Intent(this, AddActivity::class.java)
                .putExtra(AddActivity.EXTRA_TXN_ID, txn.id)
        )
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101
                )
            }
        }
    }

    private fun openNotificationAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}
