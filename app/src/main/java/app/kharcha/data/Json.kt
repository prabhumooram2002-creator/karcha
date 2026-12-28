package app.kharcha.data

import app.kharcha.core.*
import org.json.JSONArray
import org.json.JSONObject

/** Converts [AppData] to and from JSON. Missing fields fall back to defaults, so old backups still load. */
object Json {
    const val VERSION = 2

    fun encode(d: AppData): String = JSONObject().apply {
        put("version", VERSION)
        put("txns", arr(d.txns) { t -> JSONObject()
            .put("id", t.id).put("type", t.type.name).put("amount", t.amount).put("origAmount", t.origAmount)
            .put("currency", t.currency).put("categoryId", t.categoryId).put("merchant", t.merchant).put("note", t.note)
            .put("date", t.date).put("createdAt", t.createdAt).put("source", t.source).put("account", t.account).put("bank", t.bank) })
        put("categories", arr(d.categories) { c -> JSONObject().put("id", c.id).put("name", c.name).put("kind", c.kind).put("color", c.color) })
        put("budgets", arr(d.budgets) { b -> JSONObject().put("id", b.id).put("categoryId", b.categoryId).put("limit", b.limit) })
        put("goals", arr(d.goals) { g -> JSONObject().put("id", g.id).put("name", g.name).put("target", g.target).put("saved", g.saved)
            .put("targetDate", g.targetDate ?: JSONObject.NULL) })
        put("loans", arr(d.loans) { l -> JSONObject().put("id", l.id).put("name", l.name).put("lender", l.lender).put("principal", l.principal)
            .put("ratePct", l.ratePct).put("tenureMonths", l.tenureMonths).put("startDate", l.startDate).put("paidEmis", l.paidEmis) })
        put("splits", arr(d.splits) { s -> JSONObject().put("id", s.id).put("title", s.title).put("total", s.total).put("paidBy", s.paidBy)
            .put("date", s.date).put("members", arr(s.members) { m -> JSONObject().put("name", m.name).put("share", m.share).put("settled", m.settled) }) })
        put("lendings", arr(d.lendings) { l -> JSONObject().put("id", l.id).put("direction", l.direction.name).put("person", l.person)
            .put("contact", l.contact).put("principal", l.principal).put("currency", l.currency).put("dateGiven", l.dateGiven)
            .put("dueDate", l.dueDate ?: JSONObject.NULL).put("ratePct", l.ratePct).put("rateBasis", l.rateBasis.name)
            .put("instalments", l.instalments).put("frequency", l.frequency.name).put("firstDue", l.firstDue ?: JSONObject.NULL)
            .put("repayments", arr(l.repayments) { r -> JSONObject().put("id", r.id).put("date", r.date).put("amount", r.amount).put("note", r.note) })
            .put("notes", l.notes).put("reminders", l.reminders).put("settledOn", l.settledOn ?: JSONObject.NULL).put("createdAt", l.createdAt) })
        put("settings", JSONObject()
            .put("rates", JSONObject().apply { d.settings.rates.forEach { (k, v) -> put(k, v) } })
            .put("reminderHour", d.settings.reminderHour).put("remindDaysBefore", d.settings.remindDaysBefore))
    }.toString()

    fun decode(text: String): AppData {
        val o = JSONObject(text)
        val cats = list(o.optJSONArray("categories")) { Category(it.getString("id"), it.getString("name"), it.optString("kind", "expense"), it.optInt("color", 0)) }
        val s = o.optJSONObject("settings")
        val rates = LinkedHashMap<String, Double>(DEFAULT_RATES)
        s?.optJSONObject("rates")?.let { r -> r.keys().forEach { k -> rates[k] = r.getDouble(k) } }
        return AppData(
            txns = list(o.optJSONArray("txns")) {
                val amt = it.getDouble("amount")
                Txn(it.getString("id"), TxnType.valueOf(it.optString("type", "EXPENSE")), amt, it.optDouble("origAmount", amt),
                    it.optString("currency", "INR"), it.optString("categoryId", "other"), it.optString("merchant"), it.optString("note"),
                    it.getLong("date"), it.optLong("createdAt", 0L), it.optString("source", "manual"), it.optString("account"), it.optString("bank"))
            },
            categories = if (cats.isEmpty()) DEFAULT_CATEGORIES else cats,
            budgets = list(o.optJSONArray("budgets")) { Budget(it.getString("id"), it.getString("categoryId"), it.getDouble("limit")) },
            goals = list(o.optJSONArray("goals")) {
                Goal(it.getString("id"), it.getString("name"), it.getDouble("target"), it.optDouble("saved", 0.0),
                    if (it.isNull("targetDate")) null else it.optLong("targetDate"))
            },
            loans = list(o.optJSONArray("loans")) {
                Loan(it.getString("id"), it.getString("name"), it.optString("lender"), it.getDouble("principal"), it.optDouble("ratePct", 0.0),
                    it.optInt("tenureMonths", 12), it.getLong("startDate"), it.optInt("paidEmis", 0))
            },
            splits = list(o.optJSONArray("splits")) {
                Split(it.getString("id"), it.getString("title"), it.getDouble("total"), it.optString("paidBy", "Me"), it.getLong("date"),
                    list(it.optJSONArray("members")) { m -> SplitMember(m.getString("name"), m.getDouble("share"), m.optBoolean("settled", false)) })
            },
            lendings = list(o.optJSONArray("lendings")) {
                Lending(it.getString("id"), enumOr(it.optString("direction"), Direction.LENT), it.optString("person", "Someone"),
                    it.optString("contact"), it.getDouble("principal"), it.optString("currency", "INR"), it.getLong("dateGiven"),
                    longOrNull(it, "dueDate"), it.optDouble("ratePct", 0.0), enumOr(it.optString("rateBasis"), RateBasis.FLAT),
                    it.optInt("instalments", 1).coerceAtLeast(1), enumOr(it.optString("frequency"), Frequency.MONTHLY), longOrNull(it, "firstDue"),
                    list(it.optJSONArray("repayments")) { r -> Repayment(r.getString("id"), r.getLong("date"), r.getDouble("amount"), r.optString("note")) },
                    it.optString("notes"), it.optBoolean("reminders", true), longOrNull(it, "settledOn"), it.optLong("createdAt", 0L))
            },
            settings = Settings(rates = rates, reminderHour = s?.optInt("reminderHour", 9) ?: 9,
                remindDaysBefore = s?.optInt("remindDaysBefore", 1) ?: 1),
        )
    }

    private fun longOrNull(o: JSONObject, k: String): Long? = if (!o.has(k) || o.isNull(k)) null else o.getLong(k)
    private inline fun <reified E : Enum<E>> enumOr(name: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private fun <T> arr(items: List<T>, f: (T) -> JSONObject): JSONArray = JSONArray().apply { items.forEach { put(f(it)) } }
    private fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> =
        if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }
}
