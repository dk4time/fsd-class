package com.fsd.approvalworkflow.request.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One document per sequence, e.g. { _id: "requestNo-2026", seq: 14 } (Stage 1, 03 §4.5). */
@Document(collection = "counters")
public record Counter(@Id String id, long seq) {
}
