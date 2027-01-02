package com.kshitiz.samachar24.ui.screen

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.view.LayoutInflater
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.model.PastAlert
import com.kshitiz.samachar24.databinding.BottomSheetRelatedSourcesBinding
import com.kshitiz.samachar24.databinding.ItemRelatedSourceBinding
import com.kshitiz.samachar24.util.TextUtils

/** Lists recent breaking news alerts, so that one swiped away can still be read. */
object PastAlertsSheet {

    fun show(context: Context, alerts: List<Pair<PastAlert, NewsItem>>) {
        val dialog = BottomSheetDialog(context)
        val inflater = LayoutInflater.from(context)
        val sheet = BottomSheetRelatedSourcesBinding.inflate(inflater)
        sheet.sheetTitle.setText(R.string.past_alerts_title)
        sheet.sheetSubtitle.setText(
            if (alerts.isEmpty()) R.string.past_alerts_empty else R.string.past_alerts_subtitle
        )
        alerts.forEach { (alert, article) ->
            val row = ItemRelatedSourceBinding.inflate(inflater, sheet.relatedSourcesContainer, true)
            row.relatedSourceName.text = context.resources.getQuantityString(
                R.plurals.covered_by, alert.sourceCount, alert.sourceCount
            )
            val time = DateUtils.getRelativeTimeSpanString(
                alert.shownAtMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
            )
            row.relatedSourceDate.text = context.getString(R.string.past_alerts_time, time)
            row.relatedSourceTitle.text = TextUtils.parseHtml(article.title).trim()
            val monogram = TextUtils.createMonogramDrawable(article.source)
            Glide.with(context).load(article.sourceImg).placeholder(monogram).error(monogram).into(row.relatedSourceLogo)
            row.root.setOnClickListener {
                dialog.dismiss()
                context.startActivity(
                    Intent(context, DetailFeed::class.java).putExtra(DetailFeed.EXTRA_NEWS_ID, article.id)
                )
            }
        }
        dialog.setContentView(sheet.root)
        dialog.show()
    }
}
