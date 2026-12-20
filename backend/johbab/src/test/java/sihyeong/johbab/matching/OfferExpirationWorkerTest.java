package sihyeong.johbab.matching;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import sihyeong.johbab.matching.application.OfferExpirationWorker;
import sihyeong.johbab.matching.application.OfferLifecycleService;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;

class OfferExpirationWorkerTest {
 @Test void failedEarlierItemsAreRetriedAfterLaterItemsWithoutStarvation() {
  var offers=mock(MealOfferRepository.class);var service=mock(OfferLifecycleService.class);
  when(offers.maxDueId(any())).thenReturn(2L);
  when(offers.dueIds(any(),eq(0L),eq(2L),any())).thenReturn(List.of(1L));
  when(offers.dueIds(any(),eq(1L),eq(2L),any())).thenReturn(List.of(2L));
  when(service.expireOne(eq(1L),any())).thenThrow(new IllegalStateException()).thenReturn(true);
  var worker=new OfferExpirationWorker(offers,service);
  worker.run();worker.run();worker.run();
  verify(service,times(2)).expireOne(eq(1L),any());
  verify(service).expireOne(eq(2L),any());
 }
 @Test void scanFailureDoesNotAdvanceCursor() {
  var offers=mock(MealOfferRepository.class);var service=mock(OfferLifecycleService.class);
  when(offers.maxDueId(any())).thenReturn(2L);
  when(offers.dueIds(any(),eq(0L),eq(2L),any())).thenThrow(new IllegalStateException()).thenReturn(List.of(1L,2L));
  var worker=new OfferExpirationWorker(offers,service);
  worker.run();worker.run();
  verify(service).expireOne(eq(1L),any());verify(service).expireOne(eq(2L),any());
 }
}
