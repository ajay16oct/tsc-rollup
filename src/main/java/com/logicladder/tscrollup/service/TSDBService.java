package com.logicladder.tscrollup.service;

import org.json.JSONArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class TSDBService {

	Logger logger = LoggerFactory.getLogger(TSDBService.class);

	private WebClient webClient;;

	@Value("${com.ll.tsdbURL}")
	private String tsdbURL;

	public TSDBService(WebClient webclient) {
		this.webClient = webclient;
	}

	public ResponseEntity<String> postData(JSONArray jsonArrary) {
		logger.info("posting data to tsdb" + jsonArrary);
		ResponseEntity<String> response = webClient.post().uri(tsdbURL).contentType(MediaType.APPLICATION_JSON)
				.body(BodyInserters.fromValue(jsonArrary.toString())).retrieve().toEntity(String.class).block();
		logger.info("Repsonse from tsdb :{}", response);
		return response;
	}

}
