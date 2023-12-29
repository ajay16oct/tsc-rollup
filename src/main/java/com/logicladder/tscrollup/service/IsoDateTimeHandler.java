package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;

@Service
public class IsoDateTimeHandler {

	public String convertToLocalDateTimeWithOffset(LocalDateTime localDateTime, String offsetString) {

		ZoneOffset offset = ZoneOffset.of(offsetString);

		OffsetDateTime offsetDateTime = OffsetDateTime.of(localDateTime, offset);

		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

		return offsetDateTime.format(formatter);

	}

	public LocalDateTime convertToLocalDateTime(String dateTime) {

		DateTimeFormatter formatToDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

		LocalDateTime formattedDate = LocalDateTime.parse(dateTime, formatToDateTime);

		return formattedDate;
	}
}
