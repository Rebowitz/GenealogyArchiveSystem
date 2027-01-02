package org.genealogyarchive.places;

import org.genealogyarchive.data.ArchivalRecordRepository;
import org.genealogyarchive.data.FriendlyIdSeriesRepository;
import org.genealogyarchive.data.HistoricalDateRepository;
import org.genealogyarchive.data.JurisdictionLinkRepository;
import org.genealogyarchive.data.PlaceRepository;
import org.genealogyarchive.history.ChangeRecorder;
import org.genealogyarchive.records.VocabularyService;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

/** What the place services share. */
public record PlaceContext(PlaceRepository places, JurisdictionLinkRepository links, HistoricalDateRepository dates,
                           ArchivalRecordRepository records, VocabularyService vocabularies,
                           FriendlyIdSeriesRepository friendlyIds, TransactionTemplate tx, ChangeRecorder recorder,
                           Clock clock) {
}
