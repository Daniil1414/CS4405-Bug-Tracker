package edu.bugtracker

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.CancellationException
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val app get() = application as TrackerApp
    private val prefs by lazy { getSharedPreferences("draft", MODE_PRIVATE) }
    private lateinit var fields: List<EditText>
    private lateinit var saveButton: Button
    private var id = ""
    private var changing = false
    private var saving = false
    private val keys = listOf("title", "description", "priority", "status")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,24) }
        val scroll = ScrollView(this).apply { addView(root) }; setContentView(scroll)
        root.addView(TextView(this).apply { text = "Bug Tracker"; textSize = 24f })
        id = prefs.getString("id", null) ?: UUID.randomUUID().toString()
        fields = keys.mapIndexed { i, key -> EditText(this).apply {
            hint = listOf("Title", "Description", "LOW / MEDIUM / HIGH", "OPEN / IN_PROGRESS / CLOSED")[i]
            setText(prefs.getString(key, listOf("", "", "MEDIUM", "OPEN")[i])); root.addView(this)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { if (!changing) persist() }
                override fun afterTextChanged(s: Editable?) {}
            })
        } }
        persist()
        saveButton = Button(this).apply { text = "Save issue locally"; root.addView(this); setOnClickListener { save() } }
        root.addView(Button(this).apply { text = "New draft"; setOnClickListener { if (!saving) reset() } })
        root.addView(Button(this).apply { text = "Retry / refresh sync"; setOnClickListener { lifecycleScope.launch { app.repo.retry() } } })
        val errors = TextView(this); root.addView(errors)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; root.addView(list)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { app.repo.issues.collect { rows ->
                list.removeAllViews()
                rows.forEach { issue ->
                    list.addView(TextView(this@MainActivity).apply {
                        text = "${issue.title} | ${issue.priority} | ${issue.status}\n${issue.description}\n${if (issue.pending == null) "Synced" else issue.error ?: "Pending sync"}"
                    })
                    list.addView(Button(this@MainActivity).apply { text = "Edit"; setOnClickListener {
                        if (!saving) fill(issue.id, listOf(issue.title, issue.description, issue.priority, issue.status))
                    } })
                    list.addView(Button(this@MainActivity).apply { text = "Delete"; setOnClickListener {
                        lifecycleScope.launch { app.repo.delete(issue.id); if (id == issue.id && !saving) reset() }
                    } })
                }
            } }
            launch { app.repo.errors.collect { rows -> errors.text = rows.joinToString("\n") { "${it.title}: ${it.error}" } } }
        } }
    }
    override fun onResume() { super.onResume(); app.enqueue() }
    private fun persist() {
        val editor = prefs.edit().putString("id", id)
        keys.zip(fields).forEach { (key, field) -> editor.putString(key, field.text.toString()) }
        if (!editor.commit()) toast("Draft could not be saved to disk")
    }
    private fun fill(newId: String, values: List<String>) {
        changing = true; id = newId; fields.zip(values).forEach { (field, value) -> field.setText(value) }; changing = false; persist()
    }
    private fun reset() = fill(UUID.randomUUID().toString(), listOf("", "", "MEDIUM", "OPEN"))
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun save() {
        if (saving) return
        saving = true; saveButton.isEnabled = false; fields.forEach { it.isEnabled = false }
        val data = fields.map { it.text.toString() }; val savedId = id
        lifecycleScope.launch {
            try { app.repo.save(savedId, data[0], data[1], data[2].trim().uppercase(), data[3].trim().uppercase()); reset(); toast("Saved locally") }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { toast(e.message ?: "Save failed; draft retained") }
            finally { saving = false; saveButton.isEnabled = true; fields.forEach { it.isEnabled = true } }
        }
    }
}
