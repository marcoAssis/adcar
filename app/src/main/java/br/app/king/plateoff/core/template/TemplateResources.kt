package br.app.king.plateoff.core.template

import android.content.res.Resources
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.VehicleType

/** Ligação dos rótulos traduzidos (strings.xml) com os templates e o texto do anúncio. */
object TemplateResources {
    fun typeNameRes(type: VehicleType) = when (type) {
        VehicleType.CAR -> R.string.type_car
        VehicleType.MOTORCYCLE -> R.string.type_motorcycle
        VehicleType.TRUCK -> R.string.type_truck
        VehicleType.VAN -> R.string.type_van
    }

    fun labels(r: Resources, type: VehicleType) = TemplateLabels(
        typeName = r.getString(typeNameRes(type)),
        year = r.getString(R.string.field_year),
        mileage = r.getString(R.string.field_mileage),
        city = r.getString(R.string.field_city),
        contact = r.getString(R.string.contact_short),
    )
}
