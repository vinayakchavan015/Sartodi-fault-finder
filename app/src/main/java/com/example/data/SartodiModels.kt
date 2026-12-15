package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FeederType(val marathiLabel: String) {
    GAOTHAN("गावठाण"),
    AG("शेती पंप (AG)"),
    INDUSTRIAL("औद्योगिक"),
    EXPRESS("एक्सप्रेस / DFCCIL");

    companion object {
        fun fromRaw(raw: String): FeederType =
            entries.firstOrNull { it.name == raw } ?: GAOTHAN
    }
}

enum class RelayFlag(val code: String, val marathiLabel: String, val diagnosticHint: String) {
    NORMAL(
        "NORMAL",
        "सामान्य (चालू)",
        "फिडर निरोगी स्थितीत आहे; कोणताही रिले ट्रिप नाही."
    ),
    OC(
        "O/C",
        "ओव्हरकरंट (O/C)",
        "दोन किंवा तीन फेज शॉर्ट सर्किट (Phase-to-Phase), जंपर स्पर्श किंवा कंडक्टर तुटून एकत्र येण्याची शक्यता जास्त."
    ),
    EF(
        "E/F",
        "अर्थ फॉल्ट (E/F)",
        "एक फेज जमिनीशी किंवा झाडाच्या फांदीशी/पिन इन्सुलेटर पंक्चरमुळे अर्थ झाल्याची शक्यता सर्वाधिक."
    ),
    OC_EF(
        "O/C + E/F",
        "ओव्हरकरंट + अर्थ फॉल्ट",
        "मोठा शॉर्ट सर्किट किंवा कंडक्टर तुटून जमिनीवर/क्रॉस आर्मवर पडल्याचे तीव्र संकेत — ट्रायल चार्ज करण्यापूर्वी काळजी घ्या!"
    ),
    INST(
        "INST",
        "इन्स्टंटॅनियस ट्रिप (INST)",
        "उपकेंद्रापासून जवळच्या अंतरावर (पहिल्या १–२ किमी मध्ये) किंवा DTC हाय-टेन्शन बुशिंग/अरेस्टर जवळ जोरदार फॉल्ट!"
    );

    companion object {
        fun fromRaw(raw: String): RelayFlag =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class DiscussionCategory(val marathiLabel: String) {
    FAULT_METHOD("फॉल्ट शोध पद्धत"),
    HOTSPOT("संवेदनशील ठिकाण"),
    SLD_UPDATE("SLD सुधारणा"),
    FPI_PLAN("FPI नियोजन"),
    SAFETY("सुरक्षा नियम");

    companion object {
        fun fromRaw(raw: String): DiscussionCategory =
            entries.firstOrNull { it.name == raw } ?: FAULT_METHOD
    }
}

enum class FaultStatus(val marathiLabel: String) {
    OPEN("तपास सुरू"),
    LOCATED("फॉल्ट सापडला"),
    RESTORED("पुरवठा पूर्ववत");

    companion object {
        fun fromRaw(raw: String): FaultStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

/**
 * Official MSEDCL Equipment Nameplate Metadata extracted from
 * 33/11 kV Sartodi Substation (CODE: 284619) SLD — Saphale Sub-Division, Palghar.
 */
data class SartodiBayEquipment(
    val bayCode: String,
    val busSection: Int,
    val ptrLabel: String,
    val meterSerial: String,
    val ctRatio: String,
    val mf: Int,
    val hasUgCableCubicle: Boolean,
    val bypassInfo: String
)

object SartodiSubstationMetadata {
    const val SUBSTATION_CODE = "284619"
    const val SUBDIVISION_LABEL = "सफाळा शाखा, सफाळा उपविभाग, पालघर विभाग (MSEDCL)"
    const val INCOMER_33KV_LABEL = "33 kV सफाळे मेन इनकमर • CT 200/1 • MF: 600 • Meter: M32450021966"
    const val PTR1_LABEL = "5 MVA T/F-1 (ONAN) • HV CT 300/1 (X1095238) • LV-1 CT 400/5 (XD596070) • Relay 30%"
    const val PTR2_LABEL = "5 MVA T/F-2 (ONAN) • HV CT 200/1 (X1095384) • LV-2 CT 300/5 (X0400243) • Relay 44%"

    val bayOrder = listOf("205", "204", "203", "201")

    val baySpecs: Map<String, SartodiBayEquipment> = mapOf(
        "205" to SartodiBayEquipment(
            bayCode = "205",
            busSection = 1,
            ptrLabel = "Bus-1 (T/F-1 • 5 MVA)",
            meterSerial = "M32450003003",
            ctRatio = "200/5",
            mf = 40,
            hasUgCableCubicle = false,
            bypassInfo = "Bypass 205↔206 (Spare) व 204↔205 उपलब्ध"
        ),
        "204" to SartodiBayEquipment(
            bayCode = "204",
            busSection = 1,
            ptrLabel = "Bus-1 (T/F-1 • 5 MVA)",
            meterSerial = "M32450003452",
            ctRatio = "200/5",
            mf = 40,
            hasUgCableCubicle = true,
            bypassInfo = "Cable Iso + 11 kV UG Cable + Metering Cubicle • Bypass 204↔205"
        ),
        "203" to SartodiBayEquipment(
            bayCode = "203",
            busSection = 2,
            ptrLabel = "Bus-2 (T/F-2 • 5 MVA)",
            meterSerial = "M32450003001",
            ctRatio = "200/5",
            mf = 40,
            hasUgCableCubicle = false,
            bypassInfo = "Bypass 202↔203 (Spare) उपलब्ध"
        ),
        "201" to SartodiBayEquipment(
            bayCode = "201",
            busSection = 2,
            ptrLabel = "Bus-2 (T/F-2 • 5 MVA)",
            meterSerial = "M32450003002",
            ctRatio = "200/5",
            mf = 40,
            hasUgCableCubicle = false,
            bypassInfo = "Bypass 201↔202 (Spare) उपलब्ध"
        )
    )

    fun specFor(code: String): SartodiBayEquipment? = baySpecs[code]
}

@Keep
@IgnoreExtraProperties
data class FeederSection(
    val name: String = "",
    val switchName: String = "",
    val switchClosed: Boolean = true,
    val poles: Long = 12L,
    val dtcCount: Long = 1L,
    val spurName: String = "",
    val fpiInstalled: Boolean = false,
    val faultHint: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name,
        "switchName" to switchName,
        "switchClosed" to switchClosed,
        "poles" to poles,
        "dtcCount" to dtcCount,
        "spurName" to spurName,
        "fpiInstalled" to fpiInstalled,
        "faultHint" to faultHint
    )
}

@Keep
@IgnoreExtraProperties
data class FeederConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "205",
    val name: String = "",
    val feederType: String = FeederType.GAOTHAN.name,
    val conductor: String = "ACSR Rabbit",
    val lengthKm: Double = 6.0,
    val loadAmps: Long = 60L,
    val vcbClosed: Boolean = true,
    val relayFlag: String = RelayFlag.NORMAL.name,
    val faultSectionIndex: Long = -1L,
    val sections: List<FeederSection> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: FeederType get() = FeederType.fromRaw(feederType)
    val parsedRelay: RelayFlag get() = RelayFlag.fromRaw(relayFlag)
    val hasActiveFault: Boolean get() = faultSectionIndex >= 0L || parsedRelay != RelayFlag.NORMAL
    val baySpec: SartodiBayEquipment? get() = SartodiSubstationMetadata.specFor(code)

    fun isSectionEnergized(index: Int): Boolean {
        if (!vcbClosed) return false
        for (i in 0..index) {
            val sec = sections.getOrNull(i) ?: return false
            if (!sec.switchClosed) return false
        }
        return true
    }

    val totalDtcCount: Long get() = sections.sumOf { it.dtcCount }
    val totalPoles: Long get() = sections.sumOf { it.poles }
}

@Keep
@IgnoreExtraProperties
data class DiscussionNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val feederCode: String = "ALL",
    val category: String = DiscussionCategory.FAULT_METHOD.name,
    val title: String = "",
    val body: String = "",
    val authorLabel: String = "उपकेंद्र अभियंता",
    val resolved: Boolean = false,
    val upvotes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: DiscussionCategory get() = DiscussionCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class FaultLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val feederCode: String = "205",
    val feederName: String = "",
    val relayType: String = RelayFlag.EF.name,
    val isolatedSection: String = "",
    val faultCause: String = "",
    val stepsTaken: Long = 1L,
    val status: String = FaultStatus.LOCATED.name,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRelay: RelayFlag get() = RelayFlag.fromRaw(relayType)
    val parsedStatus: FaultStatus get() = FaultStatus.fromRaw(status)
}

data class FaultFindingMethod(
    val id: String,
    val title: String,
    val subtitle: String,
    val speedRating: String,
    val costLabel: String,
    val bestFor: String,
    val steps: List<String>,
    val practicalTip: String
)

object SartodiSeedData {

    /**
     * Official 4 active 11 kV feeders of 33/11 kV Sartodi Substation (CODE: 284619)
     * Bus Section-1 (T/F-1): 205 Saphale, 204 DFCCIL Express (with 11 kV UG Cable)
     * Bus Section-2 (T/F-2): 203 Navghar, 201 Pargaon
     */
    fun defaultFeeders(userId: String): List<Pair<String, FeederConfig>> = listOf(
        "feeder_205" to FeederConfig(
            userId = userId,
            code = "205",
            name = "11 kV सफाळा फिडर (205)",
            feederType = FeederType.GAOTHAN.name,
            conductor = "ACSR Rabbit",
            lengthKm = 7.4,
            loadAmps = 78L,
            vcbClosed = true,
            relayFlag = RelayFlag.NORMAL.name,
            faultSectionIndex = -1L,
            sections = listOf(
                FeederSection(
                    name = "विभाग १: सरतोडी उपकेंद्र ते सफाळा फाटा",
                    switchName = "AB-205A",
                    switchClosed = true,
                    poles = 20L,
                    dtcCount = 3L,
                    spurName = "मुख्य रस्ता टॅपिंग",
                    fpiInstalled = true,
                    faultHint = "जंपर लूज किंवा झाडांच्या फांद्या तपासणे"
                ),
                FeederSection(
                    name = "विभाग २: सफाळा बाजारपेठ व गावठाण",
                    switchName = "AB-205B",
                    switchClosed = true,
                    poles = 26L,
                    dtcCount = 4L,
                    spurName = "स्टेशन परिसर स्पूर",
                    fpiInstalled = true,
                    faultHint = "DTC DO फ्यूज व LT शॉर्ट तपासणी"
                ),
                FeederSection(
                    name = "विभाग ३: सफाळा पूर्व वस्ती शेवट",
                    switchName = "AB-205C",
                    switchClosed = true,
                    poles = 18L,
                    dtcCount = 2L,
                    spurName = "पाणीपुरवठा टॅपिंग",
                    fpiInstalled = false,
                    faultHint = "पिन इन्सुलेटर क्रॅक किंवा गार्डिंग स्पर्श"
                )
            )
        ),
        "feeder_204" to FeederConfig(
            userId = userId,
            code = "204",
            name = "11 kV DFCCIL Express (204)",
            feederType = FeederType.EXPRESS.name,
            conductor = "11kV UG Cable + ACSR Dog",
            lengthKm = 5.2,
            loadAmps = 64L,
            vcbClosed = true,
            relayFlag = RelayFlag.NORMAL.name,
            faultSectionIndex = -1L,
            sections = listOf(
                FeederSection(
                    name = "विभाग १: उपकेंद्र UG केबल ते मीटरिंग क्यूबिकल",
                    switchName = "CABLE-ISO",
                    switchClosed = true,
                    poles = 8L,
                    dtcCount = 1L,
                    spurName = "11 kV Metering Cubicle",
                    fpiInstalled = true,
                    faultHint = "UG केबल टर्मिनेशन / जॉइंट मेगर (5 kV IR) तपासणी"
                ),
                FeederSection(
                    name = "विभाग २: DFCCIL एक्सप्रेस मुख्य टप्पा",
                    switchName = "AB-204B",
                    switchClosed = true,
                    poles = 22L,
                    dtcCount = 1L,
                    spurName = "रेल्वे क्रॉसिंग स्पॅन",
                    fpiInstalled = true,
                    faultHint = "LA (Lightning Arrester) व डिस्क इन्सुलेटर तपासणी"
                ),
                FeederSection(
                    name = "विभाग ३: DFCCIL टर्मिनल पॉवर पॉइंट",
                    switchName = "AB-204C",
                    switchClosed = true,
                    poles = 16L,
                    dtcCount = 1L,
                    spurName = "DFCCIL TSS / Auxiliary",
                    fpiInstalled = false,
                    faultHint = "ग्राहक HT ब्रेकर व CT/PT क्यूबिकल तपासणी"
                )
            )
        ),
        "feeder_203" to FeederConfig(
            userId = userId,
            code = "203",
            name = "11 kV नवघर फिडर (203)",
            feederType = FeederType.AG.name,
            conductor = "ACSR Weasel",
            lengthKm = 10.2,
            loadAmps = 86L,
            vcbClosed = true,
            relayFlag = RelayFlag.NORMAL.name,
            faultSectionIndex = -1L,
            sections = listOf(
                FeederSection(
                    name = "विभाग १: उपकेंद्र ते नवघर प्रवेश मार्ग",
                    switchName = "AB-203A",
                    switchClosed = true,
                    poles = 22L,
                    dtcCount = 2L,
                    spurName = "दक्षिण शिवार टॅपिंग",
                    fpiInstalled = true,
                    faultHint = "रोड क्रॉसिंग गार्डिंग व LA तपासणी"
                ),
                FeederSection(
                    name = "विभाग २: नवघर मुख्य गाव व वस्ती",
                    switchName = "AB-203B",
                    switchClosed = true,
                    poles = 28L,
                    dtcCount = 3L,
                    spurName = "बागायत पंप स्पूर",
                    fpiInstalled = false,
                    faultHint = "झाडांच्या फांद्या व पिन इन्सुलेटर पंक्चर प्रवण क्षेत्र"
                ),
                FeederSection(
                    name = "विभाग ३: नवघर शेती पट्टा",
                    switchName = "AB-203C",
                    switchClosed = true,
                    poles = 26L,
                    dtcCount = 3L,
                    spurName = "नाला पार टॅपिंग",
                    fpiInstalled = false,
                    faultHint = "जंपर कट व कंडक्टर सॅग (Sag) तपासणी"
                ),
                FeederSection(
                    name = "विभाग ४: नवघर टेल एंड विभाग",
                    switchName = "AB-203D",
                    switchClosed = true,
                    poles = 20L,
                    dtcCount = 2L,
                    spurName = "शेवटची वस्ती स्पूर",
                    fpiInstalled = false,
                    faultHint = "DTC HT बुशिंग फ्लॅशओव्हर व HG फ्यूज तपासणी"
                )
            )
        ),
        "feeder_201" to FeederConfig(
            userId = userId,
            code = "201",
            name = "11 kV पारगाव फिडर (201)",
            feederType = FeederType.AG.name,
            conductor = "ACSR Weasel",
            lengthKm = 9.4,
            loadAmps = 72L,
            vcbClosed = true,
            relayFlag = RelayFlag.NORMAL.name,
            faultSectionIndex = -1L,
            sections = listOf(
                FeederSection(
                    name = "विभाग १: उपकेंद्र ते पारगाव फाटा",
                    switchName = "AB-201A",
                    switchClosed = true,
                    poles = 20L,
                    dtcCount = 2L,
                    spurName = "पश्चिम मळा टॅपिंग",
                    fpiInstalled = true,
                    faultHint = "रस्ता क्रॉसिंग व डिस्क इन्सुलेटर तपासणी"
                ),
                FeederSection(
                    name = "विभाग २: पारगाव मध्यभाग",
                    switchName = "AB-201B",
                    switchClosed = true,
                    poles = 26L,
                    dtcCount = 3L,
                    spurName = "पारगाव गावठाण स्पूर",
                    fpiInstalled = false,
                    faultHint = "पक्षी स्पर्श व पिन इन्सुलेटर तपासणी"
                ),
                FeederSection(
                    name = "विभाग ३: पारगाव खाडी/शिवार पट्टा",
                    switchName = "AB-201C",
                    switchClosed = true,
                    poles = 24L,
                    dtcCount = 2L,
                    spurName = "शेती पंप गट टॅपिंग",
                    fpiInstalled = false,
                    faultHint = "खारे वारे व इन्सुलेटर कार्बन ट्रॅकिंग तपासणी"
                ),
                FeederSection(
                    name = "विभाग ४: पारगाव शेवट विभाग",
                    switchName = "AB-201D",
                    switchClosed = true,
                    poles = 18L,
                    dtcCount = 2L,
                    spurName = "टेल एंड DTC स्पूर",
                    fpiInstalled = false,
                    faultHint = "DTC बुशिंग व अर्थिंग तपासणी"
                )
            )
        )
    )

    fun defaultDiscussions(userId: String): List<Pair<String, DiscussionNote>> = listOf(
        "disc_1" to DiscussionNote(
            userId = userId,
            feederCode = "ALL",
            category = DiscussionCategory.FAULT_METHOD.name,
            title = "11 kV G.O. Bus Coupler (OPEN/CLOSED) नुसार फॉल्ट करंट तक्ता",
            body = "सरतोडी उपकेंद्रात Bus Coupler OPEN असताना 205/204 ला T/F-1 (5 MVA) आणि 203/201 ला T/F-2 (5 MVA) स्वतंत्र पुरवठा देतात. Coupler CLOSED केल्यास दोन्ही PTR पॅरलल होऊन फॉल्ट करंट जवळपास १.६ पट वाढतो — रिले करंट पाहताना Coupler स्थिती नोंदवावी.",
            authorLabel = "कनिष्ठ अभियंता (JE)",
            resolved = false,
            upvotes = 6L
        ),
        "disc_2" to DiscussionNote(
            userId = userId,
            feederCode = "204",
            category = DiscussionCategory.FAULT_METHOD.name,
            title = "204 DFCCIL Express वरील 11 kV UG Cable व Metering Cubicle चाचणी",
            body = "बे 204 वर उपकेंद्राबाहेर 11 kV UG Cable आणि Metering Cubicle आहे. ट्रिप आल्यास प्रथम Cable Isolator उघडून 5 kV मेगरने केबल फॉल्ट की ओव्हरहेड फॉल्ट हे वेगळे करावे.",
            authorLabel = "उपकेंद्र ऑपरेटर",
            resolved = false,
            upvotes = 5L
        ),
        "disc_3" to DiscussionNote(
            userId = userId,
            feederCode = "203",
            category = DiscussionCategory.FPI_PLAN.name,
            title = "203 नवघर व 201 पारगाव फिडरवर मुख्य T-पॉइंट्सना FPI बसवणे",
            body = "203 नवघर व 201 पारगाव हे लांब ग्रामीण/शेती फिडर आहेत. मध्यवर्ती AB स्विच व मोठ्या स्पूरवर FPI बसवल्यास फॉल्ट करंट अंदाजासोबतच नेमकी शाखा त्वरित ओळखता येईल.",
            authorLabel = "मुख्य लाइनमन",
            resolved = false,
            upvotes = 4L
        ),
        "disc_4" to DiscussionNote(
            userId = userId,
            feederCode = "ALL",
            category = DiscussionCategory.SAFETY.name,
            title = "बायपास (205↔206, 204↔205, 202↔203, 201↔202) वापरताना PTW नियम",
            body = "कोणताही Spare Bay (206 किंवा 202) बायपास वापरून फिडर चार्ज करण्यापूर्वी मुख्य VCB रॅक-आउट, CT/रिले सेटिंग तपासणी आणि लेखी PTW नोंद अनिवार्य ठेवावी.",
            authorLabel = "उपकार्यकारी अभियंता (Dy.EE)",
            resolved = true,
            upvotes = 7L
        )
    )

    val faultFindingMethods: List<FaultFindingMethod> = listOf(
        FaultFindingMethod(
            id = "impedance_fault_current",
            title = "१. फॉल्ट करंट इम्पीडन्स अंतर व एरिया तंत्र (नवीन)",
            subtitle = "सरतोडी 5 MVA PTR + CT 200/5 करंटवरून थेट एरिया अंदाज",
            speedRating = "तात्काळ (< १ मिनिट)",
            costLabel = "₹० (डिजिटल रिले)",
            bestFor = "205, 204, 203, 201 वर त्वरित निरोगी भाग रिस्टोअर करणे",
            steps = listOf(
                "डिजिटल रिलेवरील Ir, Iy, Ib आणि In (Amps) तसेच Bus Coupler (OPEN/CLOSED) स्थिती नोंदवा.",
                "फॉल्ट करंटवरून फॉल्ट प्रकार (L-G, L-L, L-L-G, 3-Ph) व अंदाजे किमी / खांब क्रमांक तपासा.",
                "अंदाजित फॉल्ट विभागाच्या आधीचा AB स्विच थेट उघडून मागील निरोगी भाग ५ मिनिटांत रिस्टोअर करा."
            ),
            practicalTip = "अॅपच्या 'फॉल्ट शोध -> करंटवरून एरिया शोध' टॅबमध्ये सर्व ४ फिडरचा तयार कंट्रोल-रूम तक्ता उपलब्ध आहे."
        ),
        FaultFindingMethod(
            id = "split_half",
            title = "२. अर्ध-विभाजन (Split-Half) व AB स्विच विलगीकरण",
            subtitle = "फॉल्ट करंट कमी (High-Z) असताना सर्वात विश्वसनीय पद्धत",
            speedRating = "अतिजलद (२–३ पायऱ्या)",
            costLabel = "₹० (उपलब्ध AB स्विच)",
            bestFor = "झाड स्पर्श / उच्च रोध E/F किंवा स्पूरवरील फॉल्ट",
            steps = listOf(
                "उपकेंद्रातील रिले फ्लॅग (O/C, E/F, INST) नोंदवा आणि सुरक्षिततेची खात्री करा.",
                "फिडरच्या मध्यवर्ती AB स्विचवर जाऊन तो OPEN करा व उपकेंद्रातून ट्रायल चार्ज घ्या.",
                "पुरवठा टिकल्यास मागील भाग निरोगी आहे (चालू ठेवा) आणि फॉल्ट पुढच्या भागात आहे.",
                "पुन्हा ट्रिप झाल्यास फॉल्ट मागील भागात आहे; त्या अर्ध्या भागाचे पुन्हा विभाजन करा."
            ),
            practicalTip = "४ विभागांच्या फिडरवर जास्तीत जास्त २ ते ३ वेळा स्विचिंग करून नेमका फॉल्ट विभाग सापडतो."
        ),
        FaultFindingMethod(
            id = "fpi_indicators",
            title = "३. फॉल्ट पॅसेज इंडिकेटर (FPI) स्मार्ट पद्धत",
            subtitle = "सारख्याच अंतरावरील दोन शाखांपैकी (Spur) नेमकी शाखा ओळखा",
            speedRating = "त्वरित (५–१० मिनिटे)",
            costLabel = "मध्यम गुंतवणूक",
            bestFor = "203 नवघर व 201 पारगाव सारखे अनेक T-पॉइंट असलेले फिडर",
            steps = listOf(
                "मुख्य लाइनवरील प्रत्येक AB स्विच व मोठ्या स्पूर T-पॉइंटवर ओव्हरहेड FPI बसवा.",
                "फॉल्ट झाल्यावर शेवटचा लाल चमकणारा FPI आणि त्यानंतरचा न चमकणारा FPI यांच्या मधल्याच भागात फॉल्ट असतो."
            ),
            practicalTip = "इम्पीडन्स करंट अंदाज + T-पॉइंट FPI हे संयोजन सर्वात अचूक आणि वेगवान मानले जाते."
        ),
        FaultFindingMethod(
            id = "megger_testing",
            title = "४. ५ kV मेगर (IR) चाचणी — 204 DFCCIL UG केबलसाठी अत्यावश्यक",
            subtitle = "भूमिगत केबल व न दिसणारा पिन इन्सुलेटर पंक्चर शोधण्यासाठी",
            speedRating = "अचूक निदान",
            costLabel = "5 kV मेगर",
            bestFor = "204 DFCCIL 11 kV UG Cable व अदृश्य अर्थ फॉल्ट",
            steps = listOf(
                "VCB व Cable Isolator उघडून केबल पूर्णपणे डिस्चार्ज करा.",
                "R-E, Y-E, B-E आणि फेज-टू-फेज इन्सुलेशन रेझिस्टन्स (MΩ) मोजा.",
                "कमी MΩ येणारा फेज सदोष केबल जॉइंट किंवा पंक्चर इन्सुलेटर दाखवतो."
            ),
            practicalTip = "204 बे वर UG केबल फॉल्ट असल्यास वारंवार ट्रायल चार्ज घेतल्यास केबल जॉइंट अधिक खराब होऊ शकतो — आधी मेगर करा."
        ),
        FaultFindingMethod(
            id = "safety_loto",
            title = "५. अनिवार्य सुरक्षा कार्यपद्धती (PTW / LOTO / बायपास नियम)",
            subtitle = "शून्य अपघात फॉल्ट दुरुस्ती नियम",
            speedRating = "प्रत्येक वेळी अनिवार्य",
            costLabel = "जीवनरक्षक मानक",
            bestFor = "सर्व ११ kV फॉल्ट शोध, बायपास व दुरुस्ती कामे",
            steps = listOf(
                "VCB बंद करून रॅक-आउट करा व संबंधित बायपास (205↔206, 204↔205, 202↔203, 201↔202) OFF असल्याची खात्री करा.",
                "ऑपरेटरकडून अधिकृत PTW क्रमांक घ्या आणि कामाच्या दोन्ही बाजूंनी अर्थिंग डिस्चार्ज रॉड लावा.",
                "काम पूर्ण झाल्यावर सर्व कर्मचारी सुरक्षित उतरल्याची खात्री करूनच PTW परत करा."
            ),
            practicalTip = "11 kV Bus Coupler किंवा Spare Bay बायपास वापरताना क्रॉस-बॅकफीड तपासणे अत्यंत गरजेचे आहे."
        )
    )
}
