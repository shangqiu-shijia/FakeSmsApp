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

    private val calendar = Calendar.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnSetDefault = findViewById<Button>(R.id.btnSetDefault)
        val etPhone = findViewById<EditText>(R.id.etPhone)
        val rbInbox = findViewById<RadioButton>(R.id.rbInbox)
        val btnPickTime = findViewById<Button>(R.id.btnPickTime)
        val tvSelectedTime = findViewById<TextView>(R.id.tvSelectedTime)
        val etBody = findViewById<EditText>(R.id.etBody)
        val btnInsert = findViewById<Button>(R.id.btnInsert)

        tvSelectedTime.text = "当前设定时间：${dateFormat.format(calendar.time)}"

        btnSetDefault.setOnClickListener {
            requestDefaultSmsApp()
        }

        btnPickTime.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    calendar.set(Calendar.YEAR, year)
                    calendar.set(Calendar.MONTH, month)
                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)

                    TimePickerDialog(
                        this,
                        { _, hourOfDay, minute ->
                            calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                            calendar.set(Calendar.MINUTE, minute)
                            calendar.set(Calendar.SECOND, 0)
                            tvSelectedTime.text = "当前设定时间：${dateFormat.format(calendar.time)}"
                        },
                        calendar.get(Calendar.HOUR_OF_DAY),
                        calendar.get(Calendar.MINUTE),
                        true
                    ).show()
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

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

            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, phone)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, calendar.timeInMillis)
                put(Telephony.Sms.READ, 1)
                put(
                    Telephony.Sms.TYPE,
                    if (isInbox) Telephony.Sms.MESSAGE_TYPE_INBOX else Telephony.Sms.MESSAGE_TYPE_SENT
                )
            }

            try {
                val inserted = contentResolver.insert(uri, values)
                if (inserted != null) {
                    Toast.makeText(this, "写入成功！切回系统短信即可查看", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "写入失败：请确认手机设置中已将本应用设为默认短信", Toast.LENGTH_LONG).show()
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
