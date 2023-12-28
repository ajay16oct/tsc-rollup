package com.logicladder.tscrollup.util;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public class IsoDateTimeHandler {

	public String convertToLocalDateTimeWithOffset(LocalDateTime localDateTime, String offsetString) {

		ZoneOffset offset = ZoneOffset.of(offsetString);

		OffsetDateTime offsetDateTime = OffsetDateTime.of(localDateTime, offset);

		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

		return offsetDateTime.format(formatter);

	}
}
