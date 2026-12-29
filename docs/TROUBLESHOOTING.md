# Troubleshooting

The same answers are in the app: three dots, Feedback, Something does not work.

## Installing

**The phone blocks the file.** Android asks whether your browser or file manager may install apps. Allow it for this one install. On Samsung phones, open Settings, Security and privacy, Auto Blocker, and turn it off while you install.

**App not installed.** Your phone needs Android 10 or later. An older version of Monogrid does not install over a newer one. Do not remove the app to get around this, because removing it deletes your songs. Export them first: Export, The song itself.

**How do I update?** Monogrid cannot use the internet, so it does not tell you about new versions. Look at the [releases](https://github.com/anuranborah99-ui/monogrid/releases) and install the new file over the old app. Your songs stay.

## Sound

**No sound.** Turn up the media volume while a song plays. Then look in Mix whether the track is muted, another one is on solo, or its slider is down.

**Crackles or gaps.** Close other apps and turn off battery saving. If it goes on, lower Unison or switch off effects on the biggest sounds. An exported file does not crackle, however full the song is.

**Sound comes too late.** Bluetooth headphones always delay sound. Use a cable or the phone's speaker when you play along or record.

**Music stops when I leave the app.** Switch on Keep sounding in the background under Connections. If it still stops, set the battery use of Monogrid to unrestricted in the phone's settings.

## MIDI and microphone

**A MIDI device does not show up.** Unlock the phone and plug the device in again. Try another cable, because some only charge. Pair Bluetooth gear in a Bluetooth MIDI app first. It then appears under Connections.

**The other gear plays nothing.** Switch on Send notes under Connections, and check the MIDI channel on the other device.

**The microphone hears nothing.** Allow the microphone for Monogrid in the phone's settings. Close calls and other apps that use it.

## Files

**A file does not open.** Use Open a file in the list of songs. Monogrid reads its own songs, MIDI files, WAV, MP3, M4A, FLAC and OGG, sounds of Vital and ZIP packs. It takes the first minute of long sounds.

**Where are my exports?** Sound and MIDI files are in `Music/Monogrid`, songs in `Download/Monogrid`.

**I changed something by mistake.** The arrow at the top takes back one step at a time.

## Still stuck?

Open the three dots, Feedback, Report a problem. The app shows you what the report says before it opens the form. Without the app, use the [report form](https://github.com/anuranborah99-ui/monogrid/issues/new?template=bug.yml).
