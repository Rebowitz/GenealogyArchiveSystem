package org.genealogyarchive.people;

import org.genealogyarchive.data.ArchivalRecordRepository;
import org.genealogyarchive.data.FriendlyIdSeriesRepository;
import org.genealogyarchive.data.HistoricalDateRepository;
import org.genealogyarchive.data.IdentityProposalRepository;
import org.genealogyarchive.data.PersonRelationshipRepository;
import org.genealogyarchive.data.PersonRepository;
import org.genealogyarchive.history.ChangeRecorder;
import org.genealogyarchive.records.VocabularyService;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

/** What the people services share. */
public record PeopleContext(PersonRepository persons, PersonRelationshipRepository relationships,
                            IdentityProposalRepository proposals, HistoricalDateRepository dates,
                            ArchivalRecordRepository records, VocabularyService vocabularies,
                            FriendlyIdSeriesRepository friendlyIds, TransactionTemplate tx, ChangeRecorder recorder,
                            Clock clock) {
}
