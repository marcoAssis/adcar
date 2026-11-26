package br.app.king.plateoff

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.app.king.plateoff.feature.camera.QuickCameraScreen
import br.app.king.plateoff.feature.listings.ListingsScreen
import br.app.king.plateoff.feature.photos.ListingCameraScreen
import br.app.king.plateoff.feature.photos.PhotosScreen
import br.app.king.plateoff.feature.photos.PhotosViewModel
import br.app.king.plateoff.feature.review.ReviewScreen
import br.app.king.plateoff.feature.review.ReviewViewModel
import br.app.king.plateoff.core.listing.ListingGoal
import br.app.king.plateoff.feature.adtext.AdTextScreen
import br.app.king.plateoff.feature.adtext.AdTextViewModel
import br.app.king.plateoff.feature.compose.ComposeScreen
import br.app.king.plateoff.feature.export.ExportScreen
import br.app.king.plateoff.feature.photos.PhotoNotesScreen
import br.app.king.plateoff.feature.photos.PhotoNotesViewModel
import br.app.king.plateoff.feature.export.ExportViewModel
import br.app.king.plateoff.feature.compose.ComposeViewModel
import br.app.king.plateoff.feature.details.DetailsScreen
import br.app.king.plateoff.feature.details.DetailsViewModel
import br.app.king.plateoff.feature.editor.EditorScreen
import br.app.king.plateoff.feature.editor.EditorViewModel
import br.app.king.plateoff.feature.settings.SettingsScreen
import br.app.king.plateoff.ui.theme.AdCarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AdCarTheme {
              // Surface raiz: fundo e cor de conteúdo do tema para todas as telas (claro e escuro).
              Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = "listings") {
                    composable("listings") {
                        ListingsScreen(
                            onOpenListing = { id -> nav.navigate("listing/$id/photos") },
                            onQuickBlur = { nav.navigate("quick") },
                            onOpenSettings = { nav.navigate("settings") },
                        )
                    }
                    composable("listing/{${PhotosViewModel.ARG_ID}}/photos", arguments = listOf(navArgument(PhotosViewModel.ARG_ID) { type = NavType.StringType })) { entry ->
                        val id = entry.arguments?.getString(PhotosViewModel.ARG_ID)
                        PhotosScreen(
                            onBack = { nav.popBackStack() },
                            onOpenCamera = { angle -> nav.navigate("listing/$id/camera" + (angle?.let { "?${PhotosViewModel.ARG_ANGLE}=${it.id}" } ?: "")) },
                            onOpenNotes = { photoId -> nav.navigate("listing/$id/notes/$photoId") },
                            onContinue = { nav.navigate("listing/$id/review") },
                        )
                    }
                    composable("listing/{${ReviewViewModel.ARG_ID}}/review", arguments = listOf(navArgument(ReviewViewModel.ARG_ID) { type = NavType.StringType })) { entry ->
                        val id = entry.arguments?.getString(ReviewViewModel.ARG_ID)
                        ReviewScreen(
                            onBack = { nav.popBackStack() },
                            onEditPhoto = { photoId -> nav.navigate("listing/$id/edit/$photoId") },
                            // Fotos para marketplace pulam dados, visual e texto: direto para a exportação das fotos limpas.
                            onContinue = { goal -> nav.navigate(if (goal == ListingGoal.PHOTOS) "listing/$id/export" else "listing/$id/details") },
                        )
                    }
                    composable("listing/{${DetailsViewModel.ARG_ID}}/details", arguments = listOf(navArgument(DetailsViewModel.ARG_ID) { type = NavType.StringType })) {
                        val id = it.arguments?.getString(DetailsViewModel.ARG_ID)
                        DetailsScreen(
                            onBack = { nav.popBackStack() },
                            onContinue = { nav.navigate("listing/$id/compose") },
                        )
                    }
                    composable("listing/{${ComposeViewModel.ARG_ID}}/compose", arguments = listOf(navArgument(ComposeViewModel.ARG_ID) { type = NavType.StringType })) {
                        val id = it.arguments?.getString(ComposeViewModel.ARG_ID)
                        ComposeScreen(
                            onBack = { nav.popBackStack() },
                            onContinue = { nav.navigate("listing/$id/text") },
                        )
                    }
                    composable("listing/{${AdTextViewModel.ARG_ID}}/text", arguments = listOf(navArgument(AdTextViewModel.ARG_ID) { type = NavType.StringType })) {
                        val id = it.arguments?.getString(AdTextViewModel.ARG_ID)
                        AdTextScreen(
                            onBack = { nav.popBackStack() },
                            onContinue = { nav.navigate("listing/$id/export") },
                        )
                    }
                    composable("listing/{${ExportViewModel.ARG_ID}}/export", arguments = listOf(navArgument(ExportViewModel.ARG_ID) { type = NavType.StringType })) {
                        val id = it.arguments?.getString(ExportViewModel.ARG_ID)
                        ExportScreen(
                            onBack = { nav.popBackStack() },
                            onEditText = { nav.popBackStack() },
                            onMakeFullAd = { nav.navigate("listing/$id/details") },
                            onDone = { nav.popBackStack("listings", inclusive = false) },
                        )
                    }
                    composable(
                        "listing/{${EditorViewModel.ARG_LISTING}}/edit/{${EditorViewModel.ARG_PHOTO}}",
                        arguments = listOf(
                            navArgument(EditorViewModel.ARG_LISTING) { type = NavType.StringType },
                            navArgument(EditorViewModel.ARG_PHOTO) { type = NavType.StringType },
                        ),
                    ) {
                        EditorScreen(onClose = { nav.popBackStack() })
                    }
                    composable(
                        "listing/{${PhotoNotesViewModel.ARG_LISTING}}/notes/{${PhotoNotesViewModel.ARG_PHOTO}}",
                        arguments = listOf(
                            navArgument(PhotoNotesViewModel.ARG_LISTING) { type = NavType.StringType },
                            navArgument(PhotoNotesViewModel.ARG_PHOTO) { type = NavType.StringType },
                        ),
                    ) { PhotoNotesScreen(onBack = { nav.popBackStack() }) }
                    composable(
                        "listing/{${PhotosViewModel.ARG_ID}}/camera?${PhotosViewModel.ARG_ANGLE}={${PhotosViewModel.ARG_ANGLE}}",
                        arguments = listOf(
                            navArgument(PhotosViewModel.ARG_ID) { type = NavType.StringType },
                            navArgument(PhotosViewModel.ARG_ANGLE) { type = NavType.StringType; nullable = true; defaultValue = null },
                        ),
                    ) {
                        ListingCameraScreen(onDone = { nav.popBackStack() })
                    }
                    // Ferramenta rápida: uma foto avulsa, sem anúncio.
                    composable("quick") {
                        QuickCameraScreen(
                            onImageReady = { file -> nav.navigate("editor/${Uri.encode(file.path)}") },
                            onClose = { nav.popBackStack() },
                        )
                    }
                    composable(
                        "editor/{${EditorViewModel.ARG_PATH}}",
                        arguments = listOf(navArgument(EditorViewModel.ARG_PATH) { type = NavType.StringType }),
                    ) {
                        EditorScreen(onClose = { nav.popBackStack() })
                    }
                    composable("settings") {
                        SettingsScreen(onBack = { nav.popBackStack() })
                    }
                }
              }
            }
        }
    }
}
