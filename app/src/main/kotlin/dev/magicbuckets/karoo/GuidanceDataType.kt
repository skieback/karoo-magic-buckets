package dev.magicbuckets.karoo

import android.content.Context
import android.widget.RemoteViews
import dev.magicbuckets.karoo.engine.BucketState
import dev.magicbuckets.karoo.engine.Guidance
import dev.magicbuckets.karoo.engine.Xss
import dev.magicbuckets.karoo.ui.GuidanceRenderer
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** The "XMB Guidance" field: work/rest state, target watts, timer. Best as one full-width row. */
class GuidanceDataType(extension: String) : DataTypeImpl(extension, "guidance") {

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        emitter.onNext(UpdateGraphicConfig(showHeader = false))
        val renderer = GuidanceRenderer(context)
        val (w, h) = config.viewSize

        fun show(state: BucketState) {
            val rv = RemoteViews(context.packageName, R.layout.buckets_view)
            rv.setImageViewBitmap(R.id.buckets_image, renderer.render(state, w, h))
            emitter.updateView(rv)
        }

        if (config.preview) {
            show(PREVIEW)
            return
        }
        val job = CoroutineScope(Dispatchers.Default).launch {
            RideSession.state.filterNotNull().distinctUntilChanged().collect { show(it) }
        }
        emitter.setCancellable { job.cancel() }
    }

    companion object {
        val PREVIEW = BucketState(
            Xss(40.0, 10.0, 2.5), Xss(20.0, 5.0, 1.0),
            guidance = Guidance(
                "INTERVAL", 385.0, 385.0, 145.0, 175.0, 6.2, 7.0, 5.0, 2.0, 6.0, 180.0,
                Double.NaN, 2490.0, 102.0, 4.0, 102.0, "INT TIME",
            ),
            currentPower = 352.0,
        )
    }
}
