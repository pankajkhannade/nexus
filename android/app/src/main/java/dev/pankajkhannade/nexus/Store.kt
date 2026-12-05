package dev.pankajkhannade.nexus

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.nexusData by preferencesDataStore("nexus")
private val STATE = stringPreferencesKey("state")
private val USAGE = stringPreferencesKey("usage")
private val FEEDBACK = stringPreferencesKey("feedback")

class NexusStore(context: Context) {
    private val app = context.applicationContext

    suspend fun read(): Saved {
        val raw = app.nexusData.data.first()[STATE] ?: return Saved()
        return decode(raw)
    }

    suspend fun write(saved: Saved) {
        app.nexusData.edit { prefs -> prefs[STATE] = encode(saved) }
    }

    suspend fun readUsage(): Usage = Usage.parse(app.nexusData.data.first()[USAGE].orEmpty())

    suspend fun writeUsage(usage: Usage) {
        app.nexusData.edit { prefs -> prefs[USAGE] = usage.serialize() }
    }

    suspend fun readFeedback(): Feedback = Feedback.parse(app.nexusData.data.first()[FEEDBACK].orEmpty())

    suspend fun writeFeedback(feedback: Feedback) {
        app.nexusData.edit { prefs -> prefs[FEEDBACK] = feedback.serialize() }
    }
}

@androidx.annotation.VisibleForTesting
internal fun encode(saved: Saved): String {
    val people = JSONArray()
    saved.people.forEach { person ->
        people.put(
            JSONObject().put("id", person.id).put("name", person.name).put("phone", person.phone)
                .put("relation", person.relation).put("askFamily", person.askFamily).put("alias", person.alias)
                .put("photo", person.photo).put("localName", person.localName),
        )
    }
    return JSONObject()
        .put("setupDone", saved.setupDone)
        .put("language", saved.language)
        .put("installDay", saved.installDay)
        .put("micAsked", saved.micAsked)
        .put("callAsked", saved.callAsked)
        .put("messageExplained", saved.messageExplained)
        .put("country", saved.country)
        .put("dial", saved.dial)
        .put("countryCode", saved.countryCode)
        .put("lastCab", saved.lastCab)
        .put("home", saved.home.address)
        .putCoordinates("home", saved.home)
        .put("office", saved.office.address)
        .putCoordinates("office", saved.office)
        .put("people", people)
        .put("pincode", saved.pincode)
        .put("services", JSONObject(saved.services as Map<*, *>))
        .put("practiceDone", saved.practiceDone)
        .put("countdown", saved.countdownSeconds)
        .put("doses", encodeDoses(saved.doses))
        .put("doseMarks", encodeMarks(saved.doseMarks))
        .put("reminders", encodeReminders(saved.reminders))
        .put("smartExplain", saved.smartExplain)
        .apply { saved.plan?.let { put("plan", encodePlan(it)) } }
        .toString()
}

@androidx.annotation.VisibleForTesting
internal fun decode(raw: String): Saved {
    val json = JSONObject(raw)
    val peopleJson = json.optJSONArray("people") ?: JSONArray()
    val dial = json.optString("dial")
    val people = (0 until peopleJson.length()).mapNotNull { index ->
        val item = peopleJson.optJSONObject(index) ?: return@mapNotNull null
        Person(
            id = item.optString("id"),
            name = item.optString("name"),
            // Older builds saved some numbers without the country code; repair on read.
            phone = repairStoredPhone(item.optString("phone"), dial),
            relation = item.optString("relation"),
            askFamily = item.optBoolean("askFamily"),
            alias = item.optString("alias"),
            photo = item.optString("photo"),
            localName = item.optString("localName"),
        )
    }
    return Saved(
        setupDone = json.optBoolean("setupDone"),
        language = json.optString("language"),
        installDay = json.optLong("installDay"),
        micAsked = json.optBoolean("micAsked"),
        callAsked = json.optBoolean("callAsked"),
        messageExplained = json.optBoolean("messageExplained"),
        country = json.optString("country"),
        dial = dial,
        countryCode = json.optString("countryCode"),
        lastCab = json.optString("lastCab"),
        home = json.readPlace("home"),
        office = json.readPlace("office"),
        people = people,
        pincode = json.optString("pincode"),
        services = json.optJSONObject("services")?.let { s -> s.keys().asSequence().associateWith { s.optString(it) } }.orEmpty(),
        practiceDone = if (json.has("practiceDone")) json.optBoolean("practiceDone") else true,
        countdownSeconds = cleanCountdown(json.optInt("countdown", DEFAULT_COUNTDOWN)),
        plan = json.optJSONObject("plan")?.let(::decodePlan),
        doses = decodeDoses(json.optJSONArray("doses")),
        doseMarks = decodeMarks(json.optJSONArray("doseMarks")),
        reminders = decodeReminders(json.optJSONArray("reminders")),
        smartExplain = json.optBoolean("smartExplain"),
    )
}

private fun encodeDoses(doses: List<Dose>): JSONArray = JSONArray().apply {
    doses.take(MAX_DOSES).forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("h", it.hour).put("m", it.minute)) }
}

private fun decodeDoses(array: JSONArray?): List<Dose> {
    if (array == null) return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val name = cleanDoseName(item.optString("name")) ?: return@mapNotNull null
        val time = cleanDoseTime(item.optInt("h", -1), item.optInt("m", -1)) ?: return@mapNotNull null
        val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        Dose(id, name, time.first, time.second)
    }.take(MAX_DOSES)
}

private fun encodeMarks(marks: List<DoseMark>): JSONArray = JSONArray().apply {
    marks.takeLast(56).forEach { put(JSONObject().put("id", it.doseId).put("day", it.day).put("taken", it.taken)) }
}

private fun decodeMarks(array: JSONArray?): List<DoseMark> {
    if (array == null) return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val day = item.optString("day")
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(day)) return@mapNotNull null
        DoseMark(item.optString("id"), day, item.optBoolean("taken"))
    }
}

private fun encodePlan(plan: PlanQueue): JSONObject {
    val steps = JSONArray()
    plan.steps.forEach { steps.put(JSONObject().put("text", it.text).put("ifNot", it.onlyIfNotWorked)) }
    return JSONObject().put("steps", steps).put("next", plan.next).put("at", plan.touchedAt)
}

/** A damaged or empty plan reads as none: a missed step is better than a wrong one. */
private fun decodePlan(json: JSONObject): PlanQueue? {
    val array = json.optJSONArray("steps") ?: return null
    val steps = (0 until array.length()).mapNotNull { i ->
        array.optJSONObject(i)?.let { PlannedStep(it.optString("text"), it.optBoolean("ifNot")) }?.takeIf { it.text.isNotBlank() }
    }
    val next = json.optInt("next", -1)
    if (steps.isEmpty() || next !in steps.indices) return null
    return PlanQueue(steps.take(MAX_PLAN_STEPS), next, json.optLong("at"))
}

private fun JSONObject.putCoordinates(key: String, place: Place): JSONObject {
    if (place.lat != null && place.lng != null) {
        put("${key}Lat", place.lat)
        put("${key}Lng", place.lng)
    }
    return this
}

private fun JSONObject.readPlace(key: String): Place {
    val lat = optDouble("${key}Lat").takeUnless { it.isNaN() }
    val lng = optDouble("${key}Lng").takeUnless { it.isNaN() }
    return Place(optString(key), lat, lng)
}

private fun encodeReminders(reminders: List<Reminder>): JSONArray = JSONArray().apply {
    reminders.take(MAX_REMINDERS).forEach {
        put(JSONObject().put("id", it.id).put("kind", it.kind.key).put("at", it.atMs).put("event", it.eventMs).put("hasTime", it.hasTime))
    }
}

private fun decodeReminders(array: JSONArray?): List<Reminder> {
    array ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val kind = ReminderKind.from(item.optString("kind")) ?: return@mapNotNull null
        val at = item.optLong("at", 0L).takeIf { it > 0 } ?: return@mapNotNull null
        Reminder(item.optString("id").ifBlank { return@mapNotNull null }, kind, at, item.optLong("event", at), item.optBoolean("hasTime", true))
    }
}
