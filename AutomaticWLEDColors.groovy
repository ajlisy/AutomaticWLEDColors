definition(
    name: "Automatic WLED Colors",
    namespace: "custom.automaticwledcolors",
    author: "Auto-Generated",
    description: "Sets WLED effect colors based on current events using OpenAI.",
    category: "Convenience",
    importUrl: "",
    singleInstance: true
)

preferences {
    page(name: "mainPage")
}

def mainPage() {
    dynamicPage(name: "mainPage", title: "Automatic WLED Colors", uninstall: true, install: true) {
        section("OpenAI Settings") {
            input name: "openAiApiKey", type: "password", title: "OpenAI API Key", required: true
            input name: "openAiModel", type: "text", title: "OpenAI Model (e.g., gpt-4o-mini)", required: true, defaultValue: "gpt-4o-mini"
            input name: "openAiApiBase", type: "text", title: "OpenAI API Base (override, optional)", required: false, defaultValue: "https://api.openai.com"
            input name: "openAiTemperature", type: "decimal", title: "Temperature (0.0-1.0)", required: true, defaultValue: 0.2
        }
        section("Prompt & Payload") {
            input name: "basePrompt", type: "text", title: "Base Prompt", required: true, defaultValue: defaultBasePrompt(), multiple: false
            input name: "baseJsonPayload", type: "textarea", title: "Base JSON Payload", required: true, defaultValue: defaultBasePayload()
        }
        section("Schedule") {
            input name: "runFrequencyDays", type: "number", title: "Run frequency in days", required: true, defaultValue: 1
            input name: "runTime", type: "time", title: "Daily run time", required: true, defaultValue: defaultSevenAmTime()
        }
        section("Outputs: Hub Variables (optional via Maker API)") {
            paragraph "Outputs are exposed via a child device's attributes so Rule Machine can read them without any extra setup."
            input name: "createChildDevice", type: "bool", title: "Create/update child device with outputs", required: true, defaultValue: true
            input name: "childDeviceName", type: "text", title: "Child device name", required: false, defaultValue: "Automatic WLED Colors"
        }
    }
}

def installed() {
    initialize()
}

def updated() {
    unschedule()
    initialize()
}

private def initialize() {
    scheduleNextRun()
}

private def scheduleNextRun() {
    Integer freq = safeInt(settings?.runFrequencyDays, 1)
    String timeStr = settings?.runTime

    if (!timeStr) {
        timeStr = defaultSevenAmTime()
    }

    if (freq && freq > 1) {
        state.runFrequencyDays = freq
        scheduleOneTimeFromBase(timeStr, freq)
    } else {
        state.runFrequencyDays = 1
        try {
            schedule(timeStr, "handleScheduledRun")
        } catch (e) {
            log.warn "Failed to schedule at time; using daily 7am fallback: ${e}"
            def fallback = defaultSevenAmTime()
            schedule(fallback, "handleScheduledRun")
        }
    }
}

def handleScheduledRun() {
    runJob()
    Integer freq = safeInt(state?.runFrequencyDays, 1)
    if (freq > 1) {
        unschedule("handleScheduledRun")
        String timeStr = settings?.runTime ?: defaultSevenAmTime()
        scheduleOneTimeFromBase(timeStr, freq)
    }
}

private def scheduleOneTimeFromBase(String timeStr, Integer daysToAdd) {
    try {
        TimeZone tz = location?.timeZone ?: TimeZone.getTimeZone("UTC")
        def today = new Date()
        def hm = timeStr.split(":")
        int hh = (hm[0] as int)
        int mm = (hm[1] as int)
        Calendar cal = Calendar.getInstance(tz)
        cal.setTime(today)
        cal.set(Calendar.HOUR_OF_DAY, hh)
        cal.set(Calendar.MINUTE, mm)
        cal.set(Calendar.SECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, daysToAdd)
        Date nextRun = cal.getTime()
        runOnce(nextRun, "handleScheduledRun")
        log.debug "Scheduled next run for ${nextRun} (freq ${daysToAdd} days)"
    } catch (e) {
        log.warn "Failed to schedule one-time run: ${e}; falling back to daily schedule"
        try { schedule(timeStr, "handleScheduledRun") } catch (ignored) { }
    }
}

def runJob() {
    def prompt = buildPrompt()
    String model = (settings?.openAiModel ?: "gpt-4o-mini").toString()
    String apiBase = (settings?.openAiApiBase ?: "https://api.openai.com").toString()
    BigDecimal temp = (settings?.openAiTemperature ?: 0.2) as BigDecimal

    String baseJson = (settings?.baseJsonPayload ?: defaultBasePayload()).toString()

    def requestBody = [
        model: model,
        temperature: temp,
        messages: [
            [role: "system", content: "You are a JSON transformer. Only output valid compact JSON matching the input schema. Never include comments or extra text."],
            [role: "user", content: prompt + "\n\nINPUT_JSON:\n" + baseJson]
        ]
    ]

    Map params = [
        uri: apiBase,
        path: "/v1/chat/completions",
        headers: [
            Authorization: "Bearer ${settings?.openAiApiKey}",
            "Content-Type": "application/json"
        ],
        body: requestBody,
        contentType: 'application/json',
        timeout: 30
    ]

    String outputJson = null
    try {
        httpPost(params) { resp ->
            if (resp?.status == 200) {
                def data = resp?.data
                String content = data?.choices?.getAt(0)?.message?.content as String
                if (content) {
                    outputJson = extractJson(content)
                }
            } else {
                log.warn "OpenAI non-200: ${resp?.status}"
            }
        }
    } catch (ex) {
        log.error "OpenAI call failed: ${ex}"
    }

    if (!outputJson) {
        outputJson = baseJson
    }

    if (!isValidJson(outputJson)) {
        log.warn "Model output invalid JSON; using base payload"
        outputJson = baseJson
    }

    publishOutputs(outputJson)
}

private def publishOutputs(String json) {
    String whenStr = nowHuman()

    state.wled_json = json
    state.wled_last_update = whenStr

    sendLocationEvent(name: 'wled_json', value: json)
    sendLocationEvent(name: 'wled_last_update', value: whenStr)

    if (settings?.createChildDevice) {
        def child = getOrCreateChild()
        child?.sendEvent(name: 'wledJson', value: json)
        child?.sendEvent(name: 'lastUpdate', value: whenStr)
    }
}

private def getOrCreateChild() {
    try {
        String dni = "automatic-wled-colors-child-1"
        def d = getChildDevice(dni)
        if (!d && settings?.createChildDevice) {
            d = addChildDevice(
                "custom.automaticwledcolors",
                "Automatic WLED Colors Device",
                dni,
                [label: (settings?.childDeviceName ?: "Automatic WLED Colors"), isComponent: true]
            )
        }
        return d
    } catch (e) {
        log.warn "Child device create/get failed: ${e}"
        return null
    }
}

 

private static String extractJson(String content) {
    String trimmed = content?.trim()
    if (!trimmed) return null
    // Strip markdown code fences if present
    if (trimmed.startsWith("```")) {
        trimmed = trimmed.replaceFirst(/^```[a-zA-Z0-9_-]*\n?/, '')
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3)
        }
    }
    return trimmed.trim()
}

private static Boolean isValidJson(String s) {
    try {
        new groovy.json.JsonSlurper().parseText(s as String)
        return true
    } catch (ignored) {
        return false
    }
}

private String buildPrompt() {
    String userPrompt = (settings?.basePrompt ?: defaultBasePrompt()).toString()
    String today = nowHuman()
    return (
        userPrompt + "\n\nNotes:" +
        "\n- Today is ${today}." +
        "\n- Only return the modified JSON, no extra text." +
        "\n- Preserve all keys and structure from the input JSON unless changes are needed for colors/effect parameters." +
        "\n- Be concise and output compact JSON without whitespace."
    )
}

private static String nowHuman() {
    def df = new java.text.SimpleDateFormat("EEEE, MMMM d 'at' h:mma")
    df.setTimeZone(location?.timeZone ?: TimeZone.getTimeZone("UTC"))
    return df.format(new Date())
}

private static Integer safeInt(def v, Integer d) {
    try {
        return (v as Integer)
    } catch (ignored) {
        return d
    }
}

private static String defaultSevenAmTime() {
    def tz = TimeZone.getTimeZone("UTC")
    try {
        tz = location?.timeZone ?: tz
    } catch (ignored) { }
    Calendar c = Calendar.getInstance(tz)
    c.set(Calendar.HOUR_OF_DAY, 7)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    return new java.text.SimpleDateFormat("HH:mm").format(c.getTime())
}

private static String defaultBasePrompt() {
    return (
        "This json block displays purple and orange for halloween.\n\n" +
        "Set the two colors based on the following that might be happening today:\n" +
        "- If there are any holidays in the next week, such as Christmas, set to colors representing that holiday. Focus on major national holidays only\n" +
        "- If any chicago sports teams are playing tonight, set the colors to that team"
    )
}

private static String defaultBasePayload() {
    return "{" +
        "\"on\":true,\"bri\":33,\"transition\":7,\"ps\":2,\"pl\":-1,\"ledmap\":0," +
        "\"AudioReactive\":{\"on\":false},\"nl\":{\"on\":false,\"dur\":60,\"mode\":1,\"tbri\":0,\"rem\":-1}," +
        "\"udpn\":{\"send\":true,\"recv\":false,\"sgrp\":32,\"rgrp\":0},\"lor\":0,\"mainseg\":0," +
        "\"seg\":[{\"id\":0,\"start\":0,\"stop\":1020,\"len\":1020,\"grp\":2,\"spc\":8,\"of\":0,\"on\":true,\"frz\":false,\"bri\":255,\"cct\":127,\"set\":0," +
        "\"col\":[[255,119,0],[98,0,133],[0,0,0]],\"fx\":51,\"sx\":65,\"ix\":255,\"pal\":0,\"c1\":128,\"c2\":128,\"c3\":16,\"sel\":true,\"rev\":false,\"mi\":false,\"o1\":false,\"o2\":false,\"o3\":false,\"si\":0,\"m12\":0}]}"
}


