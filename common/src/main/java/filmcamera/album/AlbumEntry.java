package filmcamera.album;

import java.util.Objects;

import filmcamera.photo.PhotoData;

/** One photo in an album with its caption. The caption is always clean: see {@link #sanitize(String)}. */
public record AlbumEntry(PhotoData photo, String caption) {
	public AlbumEntry {
		Objects.requireNonNull(photo, "photo");
		caption = sanitize(caption);
	}

	/** Drops control characters and formatting codes, then cuts to {@link AlbumContents#MAX_CAPTION} characters. */
	public static String sanitize(String caption) {
		if (caption == null) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < caption.length() && out.length() < AlbumContents.MAX_CAPTION; i++) {
			char c = caption.charAt(i);
			if (c == '§') {
				i++; // a formatting code: skip it and the character after it
				continue;
			}
			if (Character.isISOControl(c) || Character.isSurrogate(c)) {
				continue;
			}
			out.append(c);
		}
		return out.toString();
	}
}
