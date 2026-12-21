package de.muenchen.appcenter.nimux.util.recognition

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.muenchen.appcenter.nimux.util.recognition.tflite.SimilarityClassifier
import de.muenchen.appcenter.nimux.util.recognition.tflite.TFLiteObjectDetectionAPIModel
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FaceRecognitionModule {

    @Provides
    @Singleton
    fun provideFaceClassifier(@ApplicationContext context: Context): SimilarityClassifier {
        return TFLiteObjectDetectionAPIModel.create(
            context.assets,
            "mobile_face_net.tflite",
            "file:///android_asset/labelmap.txt",
            112,
            false,
            context,
            false
        )
    }
}
