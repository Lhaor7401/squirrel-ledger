package com.squirrel.ledger.ui

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.squirrel.ledger.R
import com.squirrel.ledger.data.Db
import com.squirrel.ledger.util.Fmt
import com.squirrel.ledger.util.Prefs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var db: Db
    private lateinit var tvPermStatus: TextView
    private lateinit var swAuto: MaterialSwitch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        db = Db.get(this)

        tvPermStatus = findViewById(R.id.tvPermStatus)
        swAuto = findViewById(R.id.swAuto)

        swAuto.isChecked = Prefs.autoCapture(this)
        swAuto.setOnCheckedChangeListener { _, checked ->
            Prefs.setAutoCapture(this, checked)
            if (checked && !hasNotificationAccess()) {
                Toast.makeText(this, "还需要开启通知使用权才能生效", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<MaterialButton>(R.id.btnPerm).setOnClickListener {
            startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<MaterialButton>(R.id.btnExport).setOnClickListener { exportCsv() }
        findViewById<MaterialButton>(R.id.btnClear).setOnClickListener { confirmClear() }

        findViewById<TextView>(R.id.tvHelp).text = """
            1. 去「设置 → 通知使用权」里勾选「松鼠记账」，自动记账才会生效。
            2. 小米 / 华为 / OPPO / vivo 还需要在系统设置里给本应用开「自启动」，并把省电策略设为「无限制」，否则后台会被冻结，收不到通知。
            3. 付款后如果没自动记上，先检查微信、支付宝是否在系统里关闭了「通知显示详情」，关掉详情后通知里就没有金额了。
            4. 自动记账会把账单放在首页「待确认」，确认分类后才计入统计，误识别可以直接忽略。
            5. 数据只存在这台手机上，卸载前记得先导出 CSV。
        """.trimIndent()
    }

    override fun onResume() {
        super.onResume()
        updatePermStatus()
    }

    private fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    private fun updatePermStatus() {
        val enabled = hasNotificationAccess()
        tvPermStatus.text = if (enabled) "通知使用权：已开启" else "通知使用权：未开启"
        tvPermStatus.setTextColor(
            androidx.core.content.ContextCompat.getColor(
                this, if (enabled) R.color.green else R.color.expense
            )
        )
    }

    private fun exportCsv() {
        val rows = db.query(limit = 100000)
        if (rows.isEmpty()) {
            Toast.makeText(this, "还没有可导出的记录", Toast.LENGTH_SHORT).show()
            return
        }
        val sb = StringBuilder("\uFEFF时间,类型,分类,商户,金额,来源,备注\n")
        for (row in rows) {
            sb.append(escape(Fmt.day(row.time))).append(',')
                .append(escape(if (row.isIncome) "收入" else "支出")).append(',')
                .append(escape(row.category)).append(',')
                .append(escape(row.merchant)).append(',')
                .append(Fmt.money(row.amount)).append(',')
                .append(escape(row.source)).append(',')
                .append(escape(row.note)).append('\n')
        }

        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val dir = getExternalFilesDir(null) ?: filesDir
        val file = File(dir, "squirrel-ledger-$stamp.csv")
        file.writeText(sb.toString())

        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(share, "导出账单"))
        } catch (e: Exception) {
            Toast.makeText(this, "导出失败：${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun escape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle("清空全部数据")
            .setMessage("所有账单会被删除，且无法恢复。建议先导出 CSV。")
            .setPositiveButton("确认清空") { _, _ ->
                db.clearAll()
                Toast.makeText(this, "已清空", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
