package br.app.king.plateoff.core.listing

import br.app.king.plateoff.core.detection.PhotoCheck
import br.app.king.plateoff.core.geometry.MaskCodec
import org.json.JSONArray
import org.json.JSONObject

/**
 * Formato em disco do anúncio (listing.json). Tolerante: campos ausentes ou enums desconhecidos voltam ao padrão,
 * para versões futuras do app abrirem rascunhos antigos e vice-versa.
 */
object ListingJson {
    const val VERSION = 1

    fun encode(l: Listing): String = JSONObject().apply {
        put("version", VERSION)
        put("id", l.id)
        put("createdAt", l.createdAt)
        put("updatedAt", l.updatedAt)
        l.templateId?.let { put("templateId", it) }
        l.accentColor?.let { put("accentColor", it) }
        put("formats", JSONArray(l.formats))
        put("goal", l.goal.name)
        l.coverPhotoId?.let { put("coverPhotoId", it) }
        put("coverMode", l.coverMode.name)
        put("coverArtInfo", l.coverArtInfo)
        put("autoEnhance", l.autoEnhance)
        if (l.skippedAngles.isNotEmpty()) put("skippedAngles", JSONArray(l.skippedAngles))
        l.adLanguage?.let { put("adLanguage", it) }
        l.adTitle?.let { put("adTitle", it) }
        l.adBody?.let { put("adBody", it) }
        put("vehicle", JSONObject().apply {
            val v = l.vehicle
            put("type", v.type.name)
            put("make", v.make)
            put("model", v.model)
            put("version", v.version)
            v.year?.let { put("year", it) }
            v.mileage?.let { put("mileage", it) }
            put("mileageUnit", v.mileageUnit)
            v.price?.let { put("price", it) }
            put("currency", v.currency)
            put("city", v.city)
            put("state", v.state)
            put("contact", v.contact)
            put("highlights", JSONArray(v.highlights))
            put("notes", v.notes)
        })
        put("photos", JSONArray().apply {
            l.photos.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("file", p.fileName)
                    put("masks", MaskCodec.encode(p.masks))
                    put("status", p.status.name)
                    put("reviewed", p.reviewed)
                    p.angle?.let { put("angle", it) }
                    p.check?.let { put("check", it.name) }
                    if (p.suspects.isNotEmpty()) put("suspects", MaskCodec.encode(p.suspects))
                    if (p.notes.isNotEmpty()) put("notes", JSONArray().apply {
                        p.notes.forEach { n -> put(JSONObject().put("id", n.id).put("x", n.x.toDouble()).put("y", n.y.toDouble()).put("text", n.text)) }
                    })
                })
            }
        })
    }.toString()

    fun decode(text: String): Listing {
        val o = JSONObject(text)
        val v = o.optJSONObject("vehicle") ?: JSONObject()
        val vehicle = VehicleInfo(
            type = enumOr(v.optString("type"), VehicleType.CAR),
            make = v.optString("make"),
            model = v.optString("model"),
            version = v.optString("version"),
            year = v.optIntOrNull("year"),
            mileage = v.optIntOrNull("mileage"),
            mileageUnit = v.optString("mileageUnit").takeIf { it == "mi" } ?: "km",
            price = if (v.has("price") && !v.isNull("price")) v.getLong("price") else null,
            currency = v.optString("currency").ifBlank { "BRL" },
            city = v.optString("city"),
            state = v.optString("state"),
            contact = v.optString("contact"),
            highlights = v.optJSONArray("highlights")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            notes = v.optString("notes"),
        )
        val photos = o.optJSONArray("photos")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                val p = a.optJSONObject(i) ?: return@mapNotNull null
                val id = p.optString("id").ifBlank { return@mapNotNull null }
                val file = p.optString("file").ifBlank { return@mapNotNull null }
                ListingPhoto(
                    id = id,
                    fileName = file,
                    masks = MaskCodec.decode(p.optString("masks")),
                    status = enumOr(p.optString("status"), PhotoStatus.PENDING),
                    reviewed = p.optBoolean("reviewed", false),
                    angle = p.optString("angle").ifBlank { null },
                    check = p.optString("check").ifBlank { null }?.let { c -> PhotoCheck.entries.firstOrNull { it.name == c } },
                    suspects = MaskCodec.decode(p.optString("suspects")),
                    notes = p.optJSONArray("notes")?.let { na ->
                        (0 until na.length()).mapNotNull { j ->
                            val n = na.optJSONObject(j) ?: return@mapNotNull null
                            val text = n.optString("text").trim().take(PhotoNote.MAX_LENGTH)
                            if (text.isEmpty()) return@mapNotNull null
                            PhotoNote(
                                id = n.optString("id").ifBlank { "n$j" },
                                x = n.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                                y = n.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
                                text = text,
                            )
                        }.take(PhotoNote.MAX_PER_PHOTO)
                    } ?: emptyList(),
                )
            }
        } ?: emptyList()
        return Listing(
            id = o.getString("id"),
            createdAt = o.optLong("createdAt"),
            updatedAt = o.optLong("updatedAt"),
            vehicle = vehicle,
            photos = photos,
            templateId = o.optString("templateId").ifBlank { null },
            accentColor = if (o.has("accentColor")) o.getInt("accentColor") else null,
            formats = o.optJSONArray("formats")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            adLanguage = o.optString("adLanguage").ifBlank { null },
            goal = enumOr(o.optString("goal"), ListingGoal.FULL),
            coverPhotoId = o.optString("coverPhotoId").ifBlank { null },
            coverMode = enumOr(o.optString("coverMode"), CoverMode.PHOTO),
            coverArtInfo = o.optBoolean("coverArtInfo", true),
            autoEnhance = o.optBoolean("autoEnhance", true),
            skippedAngles = o.optJSONArray("skippedAngles")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            adTitle = if (o.has("adTitle") && !o.isNull("adTitle")) o.getString("adTitle") else null,
            adBody = if (o.has("adBody") && !o.isNull("adBody")) o.getString("adBody") else null,
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String, default: E): E =
        runCatching { enumValueOf<E>(name) }.getOrDefault(default)

    private fun JSONObject.optIntOrNull(key: String): Int? = if (has(key) && !isNull(key)) getInt(key) else null
}
