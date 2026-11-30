package moe.qianjunakasumi.zhixuerank.ui

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import moe.qianjunakasumi.zhixuerank.data.SubjectRank
import moe.qianjunakasumi.zhixuerank.data.ZhixueClient

class MainActivity : AppCompatActivity() {

    private lateinit var client: ZhixueClient
    private lateinit var container: LinearLayout
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        client = ZhixueClient(this)

        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        val title = TextView(this).apply {
            text = "智学网排行榜"
            textSize = 22f
        }
        status = TextView(this).apply {
            text = "未登录"
            textSize = 13f
            setPadding(0, dp(4), 0, dp(16))
        }

        val examId = EditText(this).apply {
            hint = "考试 ID（如 2024xxx），留空则用最近一场"
            textSize = 14f
        }
        val user = EditText(this).apply { hint = "智学网账号（手机号）"; textSize = 14f }
        val pwd = EditText(this).apply { hint = "密码"; textSize = 14f }
        val btn = Button(this).apply { text = "登录并计算排名" }
        val out = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        container.addView(title)
        container.addView(status)
        container.addView(examId)
        container.addView(user)
        container.addView(pwd)
        container.addView(btn)
        container.addView(out)

        setContentView(androidx.core.widget.NestedScrollView(this).apply { addView(container) })

        btn.setOnClickListener {
            val u = user.text.toString().trim()
            val p = pwd.text.toString()
            val e = examId.text.toString().trim()
            if (u.isEmpty() || p.isEmpty()) {
                Toast.makeText(this, "账号和密码都要填", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            status.text = "登录中…"
            lifecycleScope.launch {
                runCatching {
                    client.login(u, p)
                    status.text = "已登录，获取成绩中…"
                    client.fetchRanks(e.ifEmpty { "latest" })
                }.onSuccess { ranks ->
                    render(out, ranks)
                    status.text = if (ranks.isEmpty()) "已登录，但没有拿到排名数据（可能少于三科，或该考试无数据）"
                    else "共 ${ranks.size} 科，参考人数 ${ranks.first().total}"
                    pwd.text.clear()
                }.onFailure {
                    status.text = "失败：${it.message}"
                }
            }
        }
    }

    private fun render(out: LinearLayout, ranks: List<SubjectRank>) {
        out.removeAllViews()
        if (ranks.isEmpty()) return
        ranks.forEach { r ->
            out.addView(TextView(this).apply {
                text = buildString {
                    append(r.subject)
                    append("    第 ").append(r.rank).append(" 名")
                    append("    百分位 ").append(String.format("%.1f", r.percentage)).append("%")
                }
                textSize = 16f
                gravity = Gravity.START
                setPadding(0, dp(10), 0, dp(10))
            })
        }
        out.addView(TextView(this).apply {
            text = "⚠️ 名次由百分位均匀反算，仅供定性参考，不是官方排名。"
            textSize = 12f
            setPadding(0, dp(16), 0, 0)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
