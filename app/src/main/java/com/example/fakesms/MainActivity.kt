package com.example.fakesms

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private val selectedTimestamps = mutableListOf<Long>()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnSetDefault = findViewById<Button>(R.id.btnSetDefault)
        val etPhone = findViewById<EditText>(R.id.etPhone)
        val rbInbox = findViewById<RadioButton>(R.id.rbInbox)
        val btnAddTime = findViewById<Button>(R.id.btnAddTime)
        val btnClearTimes = findViewById<Button>(R.id.btnClearTimes)
        val tvSelectedTimes = findViewById<TextView>(R.id.tvSelectedTimes)
        val etBody = findViewById<EditText>(R.id.etBody)
        val btnInsert = findViewById<Button>(R.id.btnInsert)

        fun refreshTimesDisplay() {
            if (selectedTimestamps.isEmpty()) {
                tvSelectedTimes.text = "已选时间（未添加时默认按当前时间写入 1 条）：\n暂无"
            } else {
                val sb = StringBuilder("已选 ${selectedTimestamps.size} 个时间：\n")
                selectedTimestamps.forEachIndexed { index, ts ->
                    sb.append("${index + 1}. ${dateFormat.format(Date(ts))}\n")
                }
                tvSelectedTimes.text = sb.toString().trimEnd()
            }
        }

        btnSetDefault.setOnClickListener {
            requestDefaultSmsApp()
        }

        // 每次点击添加一个日期时间
        btnAddTime.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    cal.set(Calendar.YEAR, year)
                    cal.set(Calendar.MONTH, month)
                    cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)

                    TimePickerDialog(
                        this,
                        { _, hourOfDay, minute ->
                            cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                            cal.set(Calendar.MINUTE, minute)
                            cal.set(Calendar.SECOND, 0)
                            selectedTimestamps.add(cal.timeInMillis)
                            refreshTimesDisplay()
                        },
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE),
                        true
                    ).show()
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        // 清空已选时间
        btnClearTimes.setOnClickListener {
            selectedTimestamps.clear()
            refreshTimesDisplay()
            Toast.makeText(this, "已清空时间列表", Toast.LENGTH_SHORT).show()
        }

        // 批量写入系统短信
        btnInsert.setOnClickListener {
            val phone = etPhone.text.toString().trim()
            val body = etBody.text.toString().trim()

            if (phone.isEmpty() || body.isEmpty()) {
                Toast.makeText(this, "请填写号码和短信内容", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val isInbox = rbInbox.isChecked
            val uri = if (isInbox) {
                Uri.parse("content://sms/inbox")
            } else {
                Uri.parse("content://sms/sent")
            }

            val timesToInsert = if (selectedTimestamps.isEmpty()) {
                listOf(System.currentTimeMillis())
            } else {
                selectedTimestamps.toList()
            }

            var successCount = 0
            try {
                for (timestamp in timesToInsert) {
                    val values = ContentValues().apply {
                        put(Telephony.Sms.ADDRESS, phone)
                        put(Telephony.Sms.BODY, body)
                        put(Telephony.Sms.DATE, timestamp)
                        put(Telephony.Sms.READ, 1)
                        put(
                            Telephony.Sms.TYPE,
                            if (isInbox) Telephony.Sms.MESSAGE_TYPE_INBOX else Telephony.Sms.MESSAGE_TYPE_SENT
                        )
                    }
                    val inserted = contentResolver.insert(uri, values)
                    if (inserted != null) {
                        successCount++
                    }
                }

                if (successCount > 0) {
                    Toast.makeText(
                        this,
                        "批量写入完成：成功 $successCount / ${timesToInsert.size} 条！切回系统短信即可查看",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        "写入失败：请确认手机设置中已将“快信”设为默认短信",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "写入出错：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun isDefaultSmsApp(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            roleManager.isRoleHeld(RoleManager.ROLE_SMS)
        } else {
            Telephony.Sms.getDefaultSmsPackage(this) == packageName
        }
    }

    private fun requestDefaultSmsApp() {
        if (isDefaultSmsApp()) {
            Toast.makeText(this, "已经是默认短信应用了，可以直接写入", Toast.LENGTH_SHORT).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
                startActivityForResult(intent, 1001)
            }
        } else {
            val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
            intent.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
            startActivityForResult(intent, 1001)
        }
    }
}
