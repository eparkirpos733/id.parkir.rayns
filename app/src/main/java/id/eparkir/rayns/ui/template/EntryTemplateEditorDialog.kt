package id.eparkir.rayns.ui.template

import android.app.Dialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import id.eparkir.rayns.R
import id.eparkir.rayns.data.template.BarcodeFormat
import id.eparkir.rayns.data.template.BarcodeSize
import id.eparkir.rayns.data.template.EntryTemplate
import id.eparkir.rayns.data.template.EntryTemplateKeys
import id.eparkir.rayns.data.template.HeaderAlign
import id.eparkir.rayns.data.template.QrContentMode

class EntryTemplateEditorDialog(
    private val initial: EntryTemplate?,
    private val onSubmit: (template: EntryTemplate, isCreate: Boolean) -> Unit
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = requireContext()
        val view = layoutInflater.inflate(R.layout.dialog_entry_template_editor, null)

        val etName = view.findViewById<EditText>(R.id.et_name)
        val etHeader = view.findViewById<EditText>(R.id.et_header)
        val etFooter = view.findViewById<EditText>(R.id.et_footer)
        val spPaper = view.findViewById<Spinner>(R.id.sp_paper)
        val spAlign = view.findViewById<Spinner>(R.id.sp_align)
        val spBarcodeFmt = view.findViewById<Spinner>(R.id.sp_barcode_fmt)
        val spBarcodeSize = view.findViewById<Spinner>(R.id.sp_barcode_size)
        val spQrMode = view.findViewById<Spinner>(R.id.sp_qr_mode)

        val cbAddress = view.findViewById<CheckBox>(R.id.cb_address)
        val cbTicketNo = view.findViewById<CheckBox>(R.id.cb_ticket_no)
        val cbGateOp = view.findViewById<CheckBox>(R.id.cb_gate_op)
        val cbMember = view.findViewById<CheckBox>(R.id.cb_member)
        val cbCompact = view.findViewById<CheckBox>(R.id.cb_compact)

        val papers = listOf(EntryTemplateKeys.PAPER_58, EntryTemplateKeys.PAPER_80)
        val aligns = HeaderAlign.entries
        val formats = BarcodeFormat.entries
        val sizes = BarcodeSize.entries
        val qrModes = QrContentMode.entries

        spPaper.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, papers.map { "${it}mm" })
        spAlign.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, aligns.map { it.name })
        spBarcodeFmt.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, formats.map { it.name })
        spBarcodeSize.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, sizes.map { it.name })
        spQrMode.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, qrModes.map { it.name })

        val base = initial
        if (base != null) {
            etName.setText(base.name)
            etHeader.setText(base.headerTitle)
            etFooter.setText(base.footerLines.joinToString("\n"))
            spPaper.setSelection(papers.indexOf(base.paperWidthMm).coerceAtLeast(0))
            spAlign.setSelection(aligns.indexOf(base.headerAlign).coerceAtLeast(0))
            spBarcodeFmt.setSelection(formats.indexOf(base.barcodeFormat).coerceAtLeast(0))
            spBarcodeSize.setSelection(sizes.indexOf(base.barcodeSize).coerceAtLeast(0))
            spQrMode.setSelection(qrModes.indexOf(base.qrContentMode).coerceAtLeast(0))
            cbAddress.isChecked = base.showAddress
            cbTicketNo.isChecked = base.showTicketNo
            cbGateOp.isChecked = base.showGateOperator
            cbMember.isChecked = base.showMemberInfo
            cbCompact.isChecked = base.compactMode
        } else {
            spBarcodeFmt.setSelection(formats.indexOf(BarcodeFormat.CODE_128))
            spBarcodeSize.setSelection(sizes.indexOf(BarcodeSize.MEDIUM))
            cbTicketNo.isChecked = true
        }

        val isCreate = base == null
        return AlertDialog.Builder(ctx)
            .setTitle(if (isCreate) R.string.entry_tpl_add else R.string.entry_tpl_edit)
            .setView(view)
            .setPositiveButton(R.string.entry_tpl_save) { _, _ ->
                val footerLines = etFooter.text.toString()
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }

                val chosenSize = sizes[spBarcodeSize.selectedItemPosition]
                val updated = (base ?: EntryTemplate(
                    id = "",
                    code = "",
                    name = "",
                    headerTitle = ""
                )).copy(
                    name = etName.text.toString().trim().ifEmpty { base?.name.orEmpty() },
                    headerTitle = etHeader.text.toString().trim().ifEmpty { base?.headerTitle.orEmpty() },
                    headerAlign = aligns[spAlign.selectedItemPosition],
                    paperWidthMm = papers[spPaper.selectedItemPosition],
                    compactMode = cbCompact.isChecked,
                    showAddress = cbAddress.isChecked,
                    showTicketNo = cbTicketNo.isChecked,
                    showGateOperator = cbGateOp.isChecked,
                    showMemberInfo = cbMember.isChecked,
                    barcodeFormat = formats[spBarcodeFmt.selectedItemPosition],
                    barcodeSize = chosenSize,
                    qrContentMode = qrModes[spQrMode.selectedItemPosition],
                    barcodeTall = chosenSize == BarcodeSize.LARGE,
                    footerLines = footerLines
                )
                onSubmit(updated, isCreate)
            }
            .setNegativeButton(R.string.entry_tpl_cancel, null)
            .create()
    }
}
