package br.app.king.plateoff.core.listing

import br.app.king.plateoff.core.detection.PhotoCheck
import br.app.king.plateoff.core.geometry.PlateMask

enum class VehicleType { CAR, MOTORCYCLE, TRUCK, VAN }

/**
 * Para que o anúncio foi criado (atalhos da home). FULL: fluxo completo. STORY: igual, já com só o formato 9:16.
 * PHOTOS: fotos limpas para marketplace — pula dados, visual e texto; exporta só as fotos com placas ocultas.
 */
enum class ListingGoal { FULL, STORY, PHOTOS }

/** Capa do pacote: a foto escolhida (padrão, foto limpa) ou uma arte do AdCar com fotos e, se quiser, os dados. */
enum class CoverMode { PHOTO, ART }

/** Dados do veículo. Só tipo e preço serão obrigatórios no formulário; o resto é opcional. */
data class VehicleInfo(
    val type: VehicleType = VehicleType.CAR,
    val make: String = "",
    val model: String = "",
    val version: String = "",
    val year: Int? = null,
    val mileage: Int? = null,
    /** "km" ou "mi". */
    val mileageUnit: String = "km",
    /** Valor inteiro na moeda [currency] (sem centavos: anúncio de veículo não usa). */
    val price: Long? = null,
    val currency: String = "BRL",
    val city: String = "",
    /** Estado/província (no Brasil, a UF: "MG"). Opcional; vazio fora do Brasil se o usuário não informar. */
    val state: String = "",
    val contact: String = "",
    val highlights: List<String> = emptyList(),
    val notes: String = "",
) {
    /** Local como aparece no anúncio: "Belo Horizonte - MG", só a cidade ou só a UF. */
    val location get() = listOf(city.trim(), state.trim()).filter { it.isNotEmpty() }.joinToString(" - ")

    /** "Marca Modelo Versão Ano", sem partes vazias; vazio se nada foi preenchido. */
    val title get() = listOf(make, model, version).map { it.trim() }.filter { it.isNotEmpty() }
        .plus(listOfNotNull(year?.toString())).joinToString(" ")
}

/** Estado da detecção automática de placas numa foto. */
enum class PhotoStatus { PENDING, PLATES_FOUND, NO_PLATES, DETECTION_UNAVAILABLE, DETECTION_FAILED }

/**
 * Foto do anúncio: arquivo no armazenamento privado do anúncio + máscaras (coordenadas da imagem orientada).
 * [reviewed] = o usuário abriu e confirmou a foto no editor.
 */
data class ListingPhoto(
    val id: String,
    val fileName: String,
    val masks: List<PlateMask> = emptyList(),
    val status: PhotoStatus = PhotoStatus.PENDING,
    val reviewed: Boolean = false,
    /** Destaques opcionais marcados na foto (ex.: no motor, "1.0 turbo, 116 cv"). */
    val notes: List<PhotoNote> = emptyList(),
    /** Ângulo do roteiro que esta foto cumpre ([PhotoAngle.id]); null = foto livre/importada. */
    val angle: String? = null,
    /** A detecção pediu conferência humana (some quando o usuário confere a foto: [reviewed]). */
    val check: PhotoCheck? = null,
    /** "Possíveis placas" abaixo do limiar, já como máscaras expandidas: o usuário decide ocultar ou não. */
    val suspects: List<PlateMask> = emptyList(),
) {
    /** Precisa de atenção na revisão: sem modelo, falha ou conferência pedida, e ainda não conferida. */
    val needsAttention get() = !reviewed &&
        (status == PhotoStatus.DETECTION_UNAVAILABLE || status == PhotoStatus.DETECTION_FAILED || check != null)
}

/**
 * Destaque marcado num ponto da foto: [x]/[y] normalizados (0..1) na imagem já orientada, como as máscaras.
 * Desenhado como marcador + etiqueta nas fotos exportadas, se o usuário quiser.
 */
data class PhotoNote(val id: String, val x: Float, val y: Float, val text: String) {
    companion object {
        const val MAX_PER_PHOTO = 4
        const val MAX_LENGTH = 60
    }
}

/** Anúncio em rascunho. A ordem de [photos] é a ordem do anúncio; a primeira é a capa. */
data class Listing(
    val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val vehicle: VehicleInfo = VehicleInfo(),
    val photos: List<ListingPhoto> = emptyList(),
    val templateId: String? = null,
    val accentColor: Int? = null,
    /** Nomes de OutputFormat escolhidos para exportar (vazio = padrão). */
    val formats: List<String> = emptyList(),
    /** Idioma do texto do anúncio (null = idioma do app). */
    val adLanguage: String? = null,
    /** Título/descrição editados pelo usuário; null = gerado automaticamente dos dados (acompanha edições). */
    val adTitle: String? = null,
    val adBody: String? = null,
    val goal: ListingGoal = ListingGoal.FULL,
    /** Ângulos recomendados que o usuário escolheu pular ([PhotoAngle.id]). */
    val skippedAngles: List<String> = emptyList(),
    /** Foto escolhida pelo usuário como capa (fica em 1º; o roteiro guiado não a desloca). */
    val coverPhotoId: String? = null,
    val coverMode: CoverMode = CoverMode.PHOTO,
    /** Na capa em arte: incluir título, preço e dados (senão, só as fotos). */
    val coverArtInfo: Boolean = true,
    /** Ajuste automático sutil de luz e cor nas imagens exportadas (padrão: ligado). */
    val autoEnhance: Boolean = true,
) {
    val cover get() = photos.firstOrNull { it.id == coverPhotoId } ?: photos.firstOrNull()
}
