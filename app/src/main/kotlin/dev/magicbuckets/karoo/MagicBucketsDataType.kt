package dev.magicbuckets.karoo

import android.content.Context
import android.widget.RemoteViews
import dev.magicbuckets.karoo.engine.BucketState
import dev.magicbuckets.karoo.engine.Xss
import dev.magicbuckets.karoo.ui.BucketRenderer
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import timber.log.Timber

/** The graphical "Magic Buckets" data field. Best as one full-width row. */
class MagicBucketsDataType(extension: String) : DataTypeImpl(extension, "buckets") {

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        Timber.d("startView $config")
        // We draw our own title, so hide Karoo's header.
        emitter.onNext(UpdateGraphicConfig(showHeader = false))
        val renderer = BucketRenderer(context)
        val (w, h) = config.viewSize

        fun show(state: BucketState) {
            val rv = RemoteViews(context.packageName, R.layout.buckets_view)
            rv.setImageViewBitmap(R.id.buckets_image, renderer.render(state, w, h))
            emitter.updateView(rv)
        }

        if (config.preview) {
            // Page editor preview: sample numbers so you can see the layout.
            show(BucketState(Xss(40.0, 10.0, 2.5), Xss(30.8, 10.5, 1.9)))
            return
        }

        val job = CoroutineScope(Dispatchers.Default).launch {
            RideSession.state.filterNotNull().distinctUntilChanged().collect { show(it) }
        }
        emitter.setCancellable { job.cancel() }
    }
}
