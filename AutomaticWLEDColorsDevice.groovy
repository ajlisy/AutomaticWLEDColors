metadata {
	definition(name: "Automatic WLED Colors Device", namespace: "custom.automaticwledcolors", author: "Auto-Generated") {
		capability "Sensor"
		attribute "wledJson", "STRING"
		attribute "lastUpdate", "STRING"
	}
}

def installed() {}
def updated() {}


