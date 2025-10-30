#Automatic WLED Colors Spec
##Instructions
This is a Hubitat plugin that sets the colors for a WLED effect based on current events. The plugin needs to allow the user to specify a base prompt (but should pre-populate a default) and a base JSON payload from WLED. 

The base prompt should take the json payload that the user specifies and modify it based on the prompt. It should then make the JSON only from the new, modified payload available as a hub variable.

The script should run periodically based on the information provided in the inputs.

##Inputs
The script should have the following inputs:
OpenAI API Key 
Base prompt
Base JSON payload
Run frequency in days (default is 1)
Run time (default 7am)

##Outputs
It should create 2 hub variables as outputs, both strings:
wled_json - json output
wled_last_update - "Wednesday, October 29th at 10:19pm" <update with date of last run>

##Example
###Base prompt 
The base json block displays purple and orange for halloween.

Set the two colors based on the following that might be happening today:
- If there are any holidays in the next week, such as Christmas, set to colors representing that holiday. Focus on major national holidays only
- If any chicago sports teams are playing tonight, set the colors to that team's colors

###Base Payload:
{"on":true,"bri":33,"transition":7,"ps":2,"pl":-1,"ledmap":0,"AudioReactive":{"on":false},"nl":{"on":false,"dur":60,"mode":1,"tbri":0,"rem":-1},"udpn":{"send":true,"recv":false,"sgrp":32,"rgrp":0},"lor":0,"mainseg":0,"seg":[{"id":0,"start":0,"stop":1020,"len":1020,"grp":2,"spc":8,"of":0,"on":true,"frz":false,"bri":255,"cct":127,"set":0,"col":[[255,119,0],[98,0,133],[0,0,0]],"fx":51,"sx":65,"ix":255,"pal":0,"c1":128,"c2":128,"c3":16,"sel":true,"rev":false,"mi":false,"o1":false,"o2":false,"o3":false,"si":0,"m12":0}]}

###Expected output if we were near christmas -- red and green lights (Saved to Hub variable):
{"on":true,"bri":33,"transition":7,"ps":2,"pl":-1,"ledmap":0,"AudioReactive":{"on":false},"nl":{"on":false,"dur":60,"mode":1,"tbri":0,"rem":-1},"udpn":{"send":true,"recv":false,"sgrp":32,"rgrp":0},"lor":0,"mainseg":0,"seg":[{"id":0,"start":0,"stop":1020,"len":1020,"grp":2,"spc":8,"of":0,"on":true,"frz":false,"bri":255,"cct":127,"set":0,"col":[[255,0,0],[0,255,0],[0,0,0]],"fx":51,"sx":65,"ix":255,"pal":0,"c1":128,"c2":128,"c3":16,"sel":true,"rev":false,"mi":false,"o1":false,"o2":false,"o3":false,"si":0,"m12":0}]}