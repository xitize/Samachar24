package com.kshitiz.samachar24.ui.screen

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.color.MaterialColors
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.databinding.BottomSheetPradeshPickerBinding
import com.kshitiz.samachar24.databinding.ItemPradeshOptionBinding
import com.kshitiz.samachar24.util.Pradesh
import androidx.appcompat.R as AppCompatR
import com.google.android.material.R as MaterialR

@get:StringRes
val Pradesh.nameRes: Int
    get() = when (this) {
        Pradesh.ALL -> R.string.pradesh_all
        Pradesh.KOSHI -> R.string.pradesh_koshi
        Pradesh.MADHESH -> R.string.pradesh_madhesh
        Pradesh.BAGMATI -> R.string.pradesh_bagmati
        Pradesh.GANDAKI -> R.string.pradesh_gandaki
        Pradesh.LUMBINI -> R.string.pradesh_lumbini
        Pradesh.KARNALI -> R.string.pradesh_karnali
        Pradesh.SUDURPASHCHIM -> R.string.pradesh_sudurpashchim
    }

@get:StringRes
private val Pradesh.placesRes: Int
    get() = when (this) {
        Pradesh.ALL -> R.string.pradesh_all_places
        Pradesh.KOSHI -> R.string.pradesh_koshi_places
        Pradesh.MADHESH -> R.string.pradesh_madhesh_places
        Pradesh.BAGMATI -> R.string.pradesh_bagmati_places
        Pradesh.GANDAKI -> R.string.pradesh_gandaki_places
        Pradesh.LUMBINI -> R.string.pradesh_lumbini_places
        Pradesh.KARNALI -> R.string.pradesh_karnali_places
        Pradesh.SUDURPASHCHIM -> R.string.pradesh_sudurpashchim_places
    }

/** Province picker shared by the Home filter and Settings. */
object PradeshPickerSheet {

    fun show(context: Context, selectedId: String, onSelected: (Pradesh) -> Unit) {
        val dialog = BottomSheetDialog(context)
        val inflater = LayoutInflater.from(context)
        val sheet = BottomSheetPradeshPickerBinding.inflate(inflater)
        Pradesh.entries.forEach { pradesh ->
            val row = ItemPradeshOptionBinding.inflate(inflater, sheet.pradeshListContainer, false)
            bindRow(row, pradesh, isSelected = pradesh.id == selectedId)
            row.cardPradesh.setOnClickListener {
                onSelected(pradesh)
                dialog.dismiss()
            }
            sheet.pradeshListContainer.addView(row.root)
        }
        dialog.setContentView(sheet.root)
        dialog.show()
    }

    private fun bindRow(row: ItemPradeshOptionBinding, pradesh: Pradesh, isSelected: Boolean) {
        val context = row.root.context
        val isAll = pradesh == Pradesh.ALL
        row.txtPradeshName.setText(pradesh.nameRes)
        row.txtPradeshSubtitle.setText(pradesh.placesRes)
        row.txtPradeshBadge.isVisible = !isAll
        row.imgPradeshAll.isVisible = isAll
        if (!isAll) {
            // Provinces are declared in their official order, 1 to 7
            row.txtPradeshBadge.text = context.getString(R.string.number, pradesh.ordinal)
        }
        row.imgSelectedCheck.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE

        fun color(selected: Int, normal: Int) =
            MaterialColors.getColor(row.cardPradesh, if (isSelected) selected else normal)

        val badgeBg = ColorStateList.valueOf(
            color(AppCompatR.attr.colorPrimary, MaterialR.attr.colorSurfaceContainerHighest)
        )
        val badgeFg = color(MaterialR.attr.colorOnPrimary, MaterialR.attr.colorOnSurfaceVariant)
        val density = context.resources.displayMetrics.density

        row.cardPradesh.setCardBackgroundColor(
            color(MaterialR.attr.colorPrimaryContainer, MaterialR.attr.colorSurfaceContainerLow)
        )
        row.cardPradesh.strokeColor =
            color(AppCompatR.attr.colorPrimary, MaterialR.attr.colorOutlineVariant)
        row.cardPradesh.strokeWidth = ((if (isSelected) 1.6f else 0.8f) * density).toInt()
        row.txtPradeshBadge.backgroundTintList = badgeBg
        row.txtPradeshBadge.setTextColor(badgeFg)
        row.imgPradeshAll.backgroundTintList = badgeBg
        row.imgPradeshAll.imageTintList = ColorStateList.valueOf(badgeFg)
    }
}
