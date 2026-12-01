# Smart home and cameras

[Wiki home](Home.md)

## Connect to Home Assistant

1. Open **Settings → Smart home** under **Appearance**.
2. Enter the full **Home Assistant URL**, including its port if needed. Local HTTP and HTTPS addresses are accepted. Use HTTP only on a trusted local network because the connection is unencrypted.
3. Select **Sign in with phone**. Scan the QR code with your phone and sign in to Home Assistant. For a local address, keep the TV and phone on the same network.
4. Open **Favorite devices** and **Favorite scenes**. Each selection saves as you make it. Press **Back** when finished.
5. Enable **Show Smart home in the tray**. Open the tray icon to view your favorites. **Group by room** groups them using Home Assistant’s rooms. **Device names** selects the device label alone or with the room prefixed.

![Mock Smart home overlay with room groups, temperatures, a dimmer, a plug, and a window shade](images/smart-home.png)

## Control devices

Available controls match capabilities exposed by Home Assistant. Toggle switches and sockets, set brightness for dimmable lights, open or close supported shades, or adjust a thermostat’s supported heat and cool targets. Focus a slider and use the D-pad to adjust it. Couchy sends the setting after a short pause, and the displayed value reflects the state reported back by Home Assistant. Sensors are read-only and appear at the top. Press **Back** to close the overlay.

## Watch a camera and create a workflow

Add the camera to **Favorite devices** before selecting it in a camera widget. Press the widget to enlarge the rounded feed. Live motion depends on the stream Home Assistant exposes. A still image may be displayed while a stream is reconnecting or when only snapshots are supported.

1. Add the trigger device and the camera to **Favorite devices**.
2. Open **Smart home → Camera preview workflow → Select trigger device**.
3. Choose **Select trigger event**. The options depend on the device and its reported entities. Examples are **On** or **Off** for a switch or light, **Motion detected**, and **Ring**.
4. Choose **Select a camera**, then set **Preview size** to 20%, 30%, 40%, 50%, or 100%. The default is 30%.
5. Return to Couchy and test the event. The preview appears at the upper left in LTR and upper right in RTL. Press **Back** to dismiss it. Use **Clear workflow** to remove the trigger and camera and reset the size.

![Mock workflow configuration for a Doorbell Ring and a floating rounded Porch camera preview](images/camera-workflow.png)

If no trigger appears, verify the event or state is visible in Home Assistant. The workflow runs while Couchy is active. If the camera is missing from a widget’s picker, check **Favorite devices** on the connected server.
