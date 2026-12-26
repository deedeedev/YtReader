package com.deedeedev.ytreader.data

import android.content.Context
import com.deedeedev.ytreader.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.stream.StreamExtractor
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import java.io.IOException

class YoutubeRepository(
    private val context: Context,
    private val client: OkHttpClient,
    private val streamExtractorFactory: (String) -> StreamExtractor =
        { ServiceList.YouTube.getStreamExtractor(it) }
) {
    suspend fun getStreamInfo(url: String): StreamInfo = withContext(Dispatchers.IO) {
        val extractor = streamExtractorFactory(url)
        extractor.fetchPage()
        try {
            val extractedUrl: String? = extractor.url
            val streamType = extractor.streamType
            val id: String? = extractor.id
            val name: String? = extractor.name
            val ageLimit = extractor.ageLimit

            if (streamType == StreamType.NONE || extractedUrl.isNullOrEmpty() ||
                id.isNullOrEmpty() || name == null || ageLimit == -1
            ) {
                throw ExtractionException("Some important stream information was not given.")
            }

            val streamInfo = StreamInfo(
                extractor.serviceId,
                extractedUrl,
                extractor.originalUrl,
                streamType,
                id,
                name,
                ageLimit
            )

            try {
                streamInfo.setThumbnails(extractor.thumbnails)
            } catch (e: Exception) {
                streamInfo.addError(e)
            }
            try {
                streamInfo.setUploaderName(extractor.uploaderName)
            } catch (e: Exception) {
                streamInfo.addError(e)
            }
            try {
                streamInfo.setUploadDate(extractor.uploadDate)
            } catch (e: Exception) {
                streamInfo.addError(e)
            }
            try {
                streamInfo.setSubtitles(extractor.subtitlesDefault)
            } catch (e: Exception) {
                streamInfo.addError(e)
            }

            streamInfo
        } catch (e: ExtractionException) {
            val errorMessage = extractor.errorMessage
            if (errorMessage.isNullOrEmpty()) {
                throw e
            } else {
                throw ContentNotAvailableException(errorMessage, e)
            }
        }
    }

    suspend fun downloadSubtitle(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(
                    context.getString(R.string.youtube_unexpected_code, response.toString())
                )
            }
            response.body?.string() ?: ""
        }
    }

    suspend fun downloadBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(
                    context.getString(R.string.youtube_unexpected_code, response.toString())
                )
            }
            response.body?.bytes() ?: ByteArray(0)
        }
    }
}
