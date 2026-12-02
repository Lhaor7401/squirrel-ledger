package com.squirrel.ledger.ui

import android.app.DatePickerDialog
import android.content.Context
import java.util.Calendar

/** 点一下顶部的月份，弹系统日历；点中任意一天就跳到那一天所在的月份。 */
object MonthPicker {
    fun show(context: Context, initial: Calendar, onPick: (year: Int, month: Int) -> Unit) {
        val dialog = DatePickerDialog(
            context,
            { _, year, month, _ -> onPick(year, month) },
            initial.get(Calendar.YEAR),
            initial.get(Calendar.MONTH),
            initial.get(Calendar.DAY_OF_MONTH)
        )
        dialog.setTitle("选择月份（点任意一天即可）")
        dialog.show()
    }
}
