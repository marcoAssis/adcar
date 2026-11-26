package br.app.king.plateoff.core.listing

/**
 * Ângulos de foto do anúncio. [id] é a chave estável gravada na foto (igual ao manifesto do kit AdCar-Guia-Fotos).
 * Esquerda/direita = lados do veículo olhando para a frente dele.
 *
 * [camX]/[camY] e [aimX]/[aimY] posicionam câmera e alvo no diagrama vetorial visto de cima (0..1, frente para
 * cima), usado nos tipos sem ilustração do kit (moto, caminhão, van) e nos ângulos extras.
 */
enum class PhotoAngle(val id: String, val camX: Float, val camY: Float, val aimX: Float, val aimY: Float, val inside: Boolean = false) {
    FRONT_LEFT("front_left", 0.14f, 0.10f, 0.42f, 0.36f),
    FRONT("front", 0.50f, 0.01f, 0.50f, 0.20f),
    FRONT_RIGHT("front_right", 0.86f, 0.10f, 0.58f, 0.36f),
    SIDE_RIGHT("side_right", 0.94f, 0.50f, 0.64f, 0.50f),
    REAR_RIGHT("rear_right", 0.86f, 0.90f, 0.58f, 0.64f),
    REAR("rear", 0.50f, 0.99f, 0.50f, 0.80f),
    REAR_LEFT("rear_left", 0.14f, 0.90f, 0.42f, 0.64f),
    SIDE_LEFT("side_left", 0.06f, 0.50f, 0.36f, 0.50f),
    DASHBOARD("dashboard", 0.50f, 0.46f, 0.50f, 0.26f, inside = true),
    FRONT_SEATS("front_seats", 0.16f, 0.46f, 0.44f, 0.46f),
    REAR_SEATS("rear_seats", 0.16f, 0.62f, 0.44f, 0.62f),
    TRUNK("trunk", 0.50f, 0.99f, 0.50f, 0.84f),
    ENGINE("engine", 0.50f, 0.01f, 0.50f, 0.18f),
    CARGO("cargo", 0.50f, 0.99f, 0.50f, 0.70f),
    DETAILS("details", 0.14f, 0.24f, 0.32f, 0.27f);

    companion object {
        fun byId(id: String?): PhotoAngle? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Câmera e alvo para o tipo de veículo: o padrão serve para carro e van; caminhão tem a cabine no alto e a moto tem
 * motor e roda no eixo central.
 */
fun PhotoAngle.viewpoint(type: VehicleType): FloatArray = when {
    type == VehicleType.TRUCK && this == PhotoAngle.FRONT_SEATS -> floatArrayOf(0.14f, 0.18f, 0.40f, 0.18f)
    type == VehicleType.TRUCK && this == PhotoAngle.DASHBOARD -> floatArrayOf(0.50f, 0.22f, 0.50f, 0.10f)
    type == VehicleType.TRUCK && this == PhotoAngle.DETAILS -> floatArrayOf(0.12f, 0.17f, 0.28f, 0.17f)
    type == VehicleType.MOTORCYCLE && this == PhotoAngle.ENGINE -> floatArrayOf(0.16f, 0.46f, 0.41f, 0.46f)
    type == VehicleType.MOTORCYCLE && this == PhotoAngle.DETAILS -> floatArrayOf(0.20f, 0.20f, 0.44f, 0.20f)
    type == VehicleType.MOTORCYCLE && this == PhotoAngle.DASHBOARD -> floatArrayOf(0.50f, 0.46f, 0.50f, 0.33f)
    else -> floatArrayOf(camX, camY, aimX, aimY)
}

/**
 * Roteiro de fotos: 6 recomendadas (as diagonais mostram frente/traseira e lateral de uma vez, mais 2 do interior) —
 * mais fotos poluem o anúncio. As demais são opcionais, a critério do usuário. Nenhuma é obrigatória.
 */
object PhotoGuide {
    private val diagonals = listOf(PhotoAngle.FRONT_LEFT, PhotoAngle.FRONT_RIGHT, PhotoAngle.REAR_RIGHT, PhotoAngle.REAR_LEFT)

    fun recommended(type: VehicleType): List<PhotoAngle> = diagonals + when (type) {
        VehicleType.CAR -> listOf(PhotoAngle.DASHBOARD, PhotoAngle.REAR_SEATS)
        VehicleType.MOTORCYCLE -> listOf(PhotoAngle.DASHBOARD, PhotoAngle.ENGINE)
        VehicleType.TRUCK -> listOf(PhotoAngle.DASHBOARD, PhotoAngle.FRONT_SEATS)
        VehicleType.VAN -> listOf(PhotoAngle.DASHBOARD, PhotoAngle.CARGO)
    }

    fun optional(type: VehicleType): List<PhotoAngle> {
        val all = when (type) {
            VehicleType.CAR -> listOf(
                PhotoAngle.FRONT, PhotoAngle.REAR, PhotoAngle.SIDE_LEFT, PhotoAngle.SIDE_RIGHT,
                PhotoAngle.FRONT_SEATS, PhotoAngle.TRUNK, PhotoAngle.ENGINE, PhotoAngle.DETAILS,
            )
            VehicleType.MOTORCYCLE -> listOf(PhotoAngle.FRONT, PhotoAngle.REAR, PhotoAngle.SIDE_LEFT, PhotoAngle.SIDE_RIGHT, PhotoAngle.DETAILS)
            VehicleType.TRUCK -> listOf(
                PhotoAngle.FRONT, PhotoAngle.REAR, PhotoAngle.SIDE_LEFT, PhotoAngle.SIDE_RIGHT,
                PhotoAngle.CARGO, PhotoAngle.ENGINE, PhotoAngle.DETAILS,
            )
            VehicleType.VAN -> listOf(
                PhotoAngle.FRONT, PhotoAngle.REAR, PhotoAngle.SIDE_LEFT, PhotoAngle.SIDE_RIGHT,
                PhotoAngle.FRONT_SEATS, PhotoAngle.REAR_SEATS, PhotoAngle.ENGINE, PhotoAngle.DETAILS,
            )
        }
        return all - recommended(type).toSet()
    }

    fun captured(listing: Listing): Set<PhotoAngle> = listing.photos.mapNotNull { PhotoAngle.byId(it.angle) }.toSet()

    fun skipped(listing: Listing): Set<PhotoAngle> = listing.skippedAngles.mapNotNull { PhotoAngle.byId(it) }.toSet()

    /** Recomendadas ainda sem foto e não puladas, na ordem do roteiro. */
    fun pending(listing: Listing): List<PhotoAngle> {
        val done = captured(listing) + skipped(listing)
        return recommended(listing.vehicle.type).filter { it !in done }
    }

    /** Quantas das recomendadas já têm foto (progresso só conta foto de verdade, nunca ângulo pulado). */
    fun progress(listing: Listing): Int {
        val c = captured(listing)
        return recommended(listing.vehicle.type).count { it in c }
    }

    /** Próximo alvo da câmera depois de fotografar [justShot]: a próxima recomendada pendente, ou null (foto livre). */
    fun nextAfter(listing: Listing, justShot: PhotoAngle?): PhotoAngle? = pending(listing).firstOrNull { it != justShot }
}
