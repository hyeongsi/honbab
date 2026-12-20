package sihyeong.johbab.recruitment;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import sihyeong.johbab.recruitment.application.ChangeDeadlineWorker;
import sihyeong.johbab.recruitment.application.ChangeTermsService;
import sihyeong.johbab.recruitment.infrastructure.ChangeProposalRepository;

class ChangeDeadlineWorkerTest {
 @Test void retriesFailedRecordsAfterProcessingLaterRecords() {
  var proposals=mock(ChangeProposalRepository.class);var service=mock(ChangeTermsService.class);
  when(proposals.maxRelevantId(any())).thenReturn(2L);
  when(proposals.relevantIds(any(),eq(0L),eq(2L),any())).thenReturn(List.of(1L));
  when(proposals.relevantIds(any(),eq(1L),eq(2L),any())).thenReturn(List.of(2L));
  doThrow(new IllegalStateException()).doNothing().when(service).processDue(1L);
  var worker=new ChangeDeadlineWorker(proposals,service);
  worker.run();worker.run();worker.run();
  verify(service,times(2)).processDue(1L);verify(service).processDue(2L);
 }
}
