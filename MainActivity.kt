package com.myhabitgarden.app

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private data class Habit(val id: Long, var name: String, val color: Int)

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var root: LinearLayout
    private lateinit var listContainer: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var dateText: TextView
    private val habits = mutableListOf<Habit>()
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val prettyFormat = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
    private var selectedDate = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
    private var darkMode = false

    private val starterNames = listOf(
        "Microsoft Office", "Video Editing", "YouTube Video Creating", "Horror Video Preparation",
        "Forklift Studying", "Forklift Papers", "Pharmacy Studying", "Pharmacy Papers",
        "10 English Words", "Facial Treatment", "My Drugs"
    )
    private val oldDefaultNames = listOf(
        "Wake Up Early", "Drink 2L Water", "Exercise / Workout", "Read a Book",
        "Study English", "Healthy Eating", "Meditation", "Sleep on Time"
    )
    private val palette = listOf(0xFF6C9F75.toInt(), 0xFF6C91C2.toInt(), 0xFFC18BBD.toInt(), 0xFFE0A15B.toInt(), 0xFF6FAEB0.toInt(), 0xFFB77C70.toInt())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("habit_garden", MODE_PRIVATE)
        darkMode = prefs.getBoolean("dark_mode", false)
        loadHabitsAndMigrate()
        buildScreen()
    }

    private fun loadHabitsAndMigrate() {
        val raw = prefs.getString("habits", null)
        if (raw.isNullOrBlank()) {
            starterNames.forEachIndexed { i, name -> habits.add(Habit(1001L + i, name, palette[i % palette.size])) }
            saveHabits()
            prefs.edit().putBoolean("starter_migrated_v2", true).apply()
            return
        }
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                habits.add(Habit(obj.optLong("id", System.currentTimeMillis() + i), obj.optString("name", "Habit"), obj.optInt("color", palette[i % palette.size])))
            }
        } catch (_: Exception) { }

        // Upgrade only the untouched original starter list. Custom lists are kept as-is.
        if (!prefs.getBoolean("starter_migrated_v2", false)) {
            val currentNames = habits.map { it.name }
            if (currentNames == oldDefaultNames) {
                habits.clear()
                starterNames.forEachIndexed { i, name -> habits.add(Habit(1001L + i, name, palette[i % palette.size])) }
                saveHabits()
            }
            prefs.edit().putBoolean("starter_migrated_v2", true).apply()
        }
    }

    private fun saveHabits() {
        val arr = JSONArray()
        habits.forEach { h ->
            arr.put(JSONObject().put("id", h.id).put("name", h.name).put("color", h.color))
        }
        prefs.edit().putString("habits", arr.toString()).apply()
    }

    private fun dayKey(): String = dayFormat.format(selectedDate.time)
    private fun doneKey(habit: Habit): String = "done_${dayKey()}_${habit.id}"
    private fun isDone(habit: Habit): Boolean = prefs.getBoolean(doneKey(habit), false)

    private fun buildScreen() {
        val bg = if (darkMode) Color.rgb(24, 30, 27) else Color.rgb(246, 249, 244)
        val panel = if (darkMode) Color.rgb(39, 48, 43) else Color.WHITE
        val primary = if (darkMode) Color.rgb(239, 245, 238) else Color.rgb(40, 57, 43)
        val secondary = if (darkMode) Color.rgb(185, 198, 187) else Color.rgb(105, 120, 107)

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "🌱 My Habit Garden"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(primary)
        }
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(makeButton("⚙", panel, primary) { showSettings() })
        content.addView(top)
        addGap(content, 12)

        val datePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(panel, 16)
        }
        val dateRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        dateRow.addView(makeButton("‹", bg, primary) { selectedDate.add(Calendar.DAY_OF_MONTH, -1); refreshScreen() })
        dateText = TextView(this).apply { textSize = 15f; gravity = Gravity.CENTER; setTextColor(primary); typeface = Typeface.DEFAULT_BOLD }
        dateRow.addView(dateText, LinearLayout.LayoutParams(0, -2, 1f))
        dateRow.addView(makeButton("›", bg, primary) { selectedDate.add(Calendar.DAY_OF_MONTH, 1); refreshScreen() })
        datePanel.addView(dateRow)
        datePanel.addView(makeButton("Choose date / Calendar", bg, primary) { showCalendar() }, LinearLayout.LayoutParams(-1, dp(42)))
        content.addView(datePanel)
        addGap(content, 12)

        val progressPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(panel, 16)
        }
        val progressRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        progressText = TextView(this).apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(primary) }
        progressRow.addView(progressText, LinearLayout.LayoutParams(0, -2, 1f))
        val addButton = makeButton("+ Add event", 0xFF5D9568.toInt(), Color.WHITE) { showAddDialog() }
        progressRow.addView(addButton)
        progressPanel.addView(progressRow)
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(0xFF68A875.toInt())
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(if (darkMode) 0xFF526057.toInt() else 0xFFE4EAE3.toInt())
        }
        val pbParams = LinearLayout.LayoutParams(-1, dp(10)); pbParams.topMargin = dp(12)
        progressPanel.addView(progressBar, pbParams)
        content.addView(progressPanel)
        addGap(content, 14)

        TextView(this).apply {
            text = "Today's events  ·  Long-press an event to edit or delete"
            textSize = 13f
            setTextColor(secondary)
        }.also { content.addView(it) }
        addGap(content, 8)
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listContainer)
        refreshScreen()
        setContentView(root)
    }

    private fun refreshScreen() {
        if (!::root.isInitialized) return
        dateText.text = prettyFormat.format(selectedDate.time)
        listContainer.removeAllViews()
        var completed = 0
        habits.forEach { if (isDone(it)) completed++ }
        val percent = if (habits.isEmpty()) 0 else completed * 100 / habits.size
        progressText.text = "$completed / ${habits.size} completed  ·  $percent%"
        progressBar.progress = percent
        val panel = if (darkMode) Color.rgb(39, 48, 43) else Color.WHITE
        val textColor = if (darkMode) Color.rgb(239, 245, 238) else Color.rgb(40, 57, 43)
        habits.forEach { habit ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = rounded(panel, 13)
            }
            val check = CheckBox(this).apply {
                text = habit.name
                textSize = 15f
                setTextColor(textColor)
                isChecked = isDone(habit)
                buttonTintList = android.content.res.ColorStateList.valueOf(habit.color)
                setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(doneKey(habit), checked).apply(); refreshScreen() }
            }
            row.addView(check, LinearLayout.LayoutParams(0, dp(48), 1f))
            val edit = TextView(this).apply {
                text = "⋮"
                textSize = 24f
                gravity = Gravity.CENTER
                setTextColor(textColor)
                setPadding(dp(12), 0, dp(6), 0)
                setOnClickListener { showHabitActions(habit) }
                contentDescription = "Edit or delete ${habit.name}"
            }
            row.addView(edit, LinearLayout.LayoutParams(dp(40), dp(48)))
            row.setOnLongClickListener { showHabitActions(habit); true }
            val params = LinearLayout.LayoutParams(-1, -2); params.bottomMargin = dp(8)
            listContainer.addView(row, params)
        }
        if (habits.isEmpty()) {
            TextView(this).apply { text = "No events yet. Tap + Add event to begin."; setTextColor(textColor); textSize = 14f; setPadding(dp(8), dp(18), dp(8), dp(18)) }.also { listContainer.addView(it) }
        }
    }

    private fun showAddDialog() {
        val input = android.widget.EditText(this).apply { hint = "Enter event name"; setSingleLine(true); setPadding(dp(14), dp(10), dp(14), dp(10)) }
        AlertDialog.Builder(this).setTitle("Add new event").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    habits.add(Habit(nextId(), name, palette[habits.size % palette.size]))
                    saveHabits(); refreshScreen()
                } else Toast.makeText(this, "Please enter a name", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun showHabitActions(habit: Habit) {
        AlertDialog.Builder(this).setTitle(habit.name)
            .setItems(arrayOf("Rename event", "Delete event", "Cancel")) { _, which ->
                when (which) {
                    0 -> showRenameDialog(habit)
                    1 -> AlertDialog.Builder(this).setTitle("Delete event?")
                        .setMessage("${habit.name} will be removed from your event list. Its saved past tick records will remain on this phone.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete") { _, _ -> habits.removeAll { it.id == habit.id }; saveHabits(); refreshScreen() }.show()
                }
            }.show()
    }

    private fun showRenameDialog(habit: Habit) {
        val input = android.widget.EditText(this).apply { setText(habit.name); setSingleLine(true); setSelection(text.length) }
        AlertDialog.Builder(this).setTitle("Rename event").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) { habit.name = name; saveHabits(); refreshScreen() }
            }.show()
    }

    private fun showCalendar() {
        val month = selectedDate.clone() as Calendar
        val dialogLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(8)) }
        val grid = GridLayout(this).apply { columnCount = 7 }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val monthTitle = TextView(this).apply { textSize = 17f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(if (darkMode) Color.WHITE else Color.BLACK) }
        fun updateMonth() {
            monthTitle.text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.time)
        }
        header.addView(makeButton("‹", Color.TRANSPARENT, if (darkMode) Color.WHITE else Color.BLACK) { month.add(Calendar.MONTH, -1); populateCalendarGrid(grid, month); updateMonth() })
        header.addView(monthTitle, LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(makeButton("›", Color.TRANSPARENT, if (darkMode) Color.WHITE else Color.BLACK) { month.add(Calendar.MONTH, 1); populateCalendarGrid(grid, month); updateMonth() })
        dialogLayout.addView(header)
        dialogLayout.addView(grid)
        updateMonth()
        populateCalendarGrid(grid, month)
        AlertDialog.Builder(this).setTitle("Monthly progress").setView(dialogLayout).setPositiveButton("Close", null).show()
    }

    private fun populateCalendarGrid(grid: GridLayout, month: Calendar) {
        grid.removeAllViews()
        val muted = if (darkMode) 0xFFB9C6BB.toInt() else 0xFF68756B.toInt()
        val names = listOf("S", "M", "T", "W", "T", "F", "S")
        names.forEach { label ->
            val tv = TextView(this).apply { text = label; gravity = Gravity.CENTER; textSize = 12f; setTextColor(muted); setPadding(0, dp(6), 0, dp(6)) }
            grid.addView(tv, GridLayout.LayoutParams().apply { width = 0; height = dp(32); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
        val first = month.clone() as Calendar
        first.set(Calendar.DAY_OF_MONTH, 1)
        val offset = first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        repeat(offset) { grid.addView(TextView(this), GridLayout.LayoutParams().apply { width = 0; height = dp(54); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) }) }
        for (day in 1..days) {
            val date = month.clone() as Calendar
            date.set(Calendar.DAY_OF_MONTH, day)
            val key = dayFormat.format(date.time)
            val count = habits.count { prefs.getBoolean("done_${key}_${it.id}", false) }
            val pct = if (habits.isEmpty()) 0 else count * 100 / habits.size
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(1, dp(3), 1, dp(3))
                setOnClickListener { selectedDate = date; refreshScreen(); (grid.parent as? View)?.let { /* dialog stays open */ } }
            }
            val number = TextView(this).apply { text = day.toString(); gravity = Gravity.CENTER; textSize = 13f; setTextColor(if (darkMode) Color.WHITE else Color.BLACK) }
            val percent = TextView(this).apply { text = if (count == 0) "·" else "$pct%"; gravity = Gravity.CENTER; textSize = 9f; setTextColor(if (pct == 100) 0xFF65B879.toInt() else muted) }
            cell.addView(number); cell.addView(percent)
            val lp = GridLayout.LayoutParams().apply { width = 0; height = dp(54); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); setMargins(dp(1), dp(1), dp(1), dp(1)) }
            grid.addView(cell, lp)
        }
    }

    private fun showSettings() {
        val options = arrayOf(if (darkMode) "Turn off dark mode" else "Turn on dark mode", "About My Habit Garden")
        AlertDialog.Builder(this).setTitle("Settings").setItems(options) { _, which ->
            when (which) {
                0 -> { darkMode = !darkMode; prefs.edit().putBoolean("dark_mode", darkMode).apply(); buildScreen() }
                1 -> AlertDialog.Builder(this).setTitle("My Habit Garden").setMessage("Track your daily events, view monthly progress, and build consistent habits. Your data is saved on this phone.").setPositiveButton("OK", null).show()
            }
        }.show()
    }

    private fun nextId(): Long = (habits.maxOfOrNull { it.id } ?: 1000L) + 1L
    private fun makeButton(label: String, bg: Int, fg: Int, action: () -> Unit): Button = Button(this).apply {
        text = label; textSize = 13f; isAllCaps = false; setTextColor(fg); setBackground(rounded(bg, 12)); setOnClickListener { action() }
        minHeight = dp(40); minimumHeight = dp(40); minWidth = dp(42); minimumWidth = dp(42)
        setPadding(dp(10), 0, dp(10), 0)
    }
    private fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun addGap(parent: LinearLayout, height: Int) { parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height))) }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
