package com.chamthi.tn2025.core.template

import com.chamthi.tn2025.core.template.modules.BoGD2025CV1239TLModule
import com.chamthi.tn2025.core.template.modules.KiemTra15PToanModule
import com.chamthi.tn2025.core.template.modules.PhieuTN12HoaBinhModule
import com.chamthi.tn2025.core.template.modules.QM2025A4DsTlNgModule
import com.chamthi.tn2025.core.template.modules.QM2025A4Module
import com.chamthi.tn2025.core.template.modules.QM2025A4PhachStt30Module

object TemplateRegistry {

    private val templates = mutableMapOf<String, SheetTemplate>()

    init {
        register(QM2025A4Module.createTemplate())
        register(QM2025A4DsTlNgModule.createTemplate())
        register(BoGD2025CV1239TLModule.createTemplate())
        register(PhieuTN12HoaBinhModule.createTemplate())
        register(QM2025A4PhachStt30Module.createTemplate())
        register(KiemTra15PToanModule.createTemplate())
    }

    fun register(template: SheetTemplate) {
        templates[template.id] = template
    }

    fun getTemplate(id: String): SheetTemplate {
        return templates[id] ?: QM2025A4Module.createTemplate()
    }

    fun getAllTemplates(): List<SheetTemplate> {
        return templates.values.toList()
    }
}
