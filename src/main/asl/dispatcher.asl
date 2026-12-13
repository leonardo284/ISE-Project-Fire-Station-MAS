// Initialize the firefighters as available and enter the dispatch loop.
!start.

// Mark both firefighters as available before dispatching incidents.
+!start <-
    +available(firefighter);
    +available(firefighter2);
    !dispatch_loop.

// Return the acknowledgement to the pool and request a station return.
+extinguished(_X,_Y)[source(Firefighter)] <-
    -extinguished(_X,_Y)[source(Firefighter)];
    +available(Firefighter);
    +needs_return(Firefighter).

// Release an unsuccessfully handled fire and make its firefighter available again.
+task_failed(X,Y)[source(Firefighter)] <-
    -task_failed(X,Y)[source(Firefighter)];
    release_fire(X,Y);
    +available(Firefighter);
    !clear_needs_return(Firefighter).

// Mark a firefighter available after receiving its station-ready message.
+station_ready[source(Firefighter)] <-
    -station_ready[source(Firefighter)];
    +available(Firefighter);
    !clear_needs_return(Firefighter).

// Restore availability if a firefighter cannot return to its station.
+return_failed[source(Firefighter)] <-
    -return_failed[source(Firefighter)];
    +available(Firefighter);
    !clear_needs_return(Firefighter).

// Remove the return request when it is present.
+!clear_needs_return(Firefighter) : needs_return(Firefighter) <-
    -needs_return(Firefighter).

// Treat an absent return request as already cleared.
+!clear_needs_return(_) <-
    true.

// Periodically select and dispatch the next available firefighter.
+!dispatch_loop <-
    .wait(200);
    !dispatch_next;
    !dispatch_loop.

// Assign the best-scoring fire to an available firefighter and reserve it.
+!dispatch_next : available(Firefighter) & fire_score(Firefighter,X,Y,Score) & fire(X,Y) &
    not (available(Other) & fire_score(Other,_,_,OtherScore) & OtherScore > Score) <-
    reserve_fire(X,Y);
    -available(Firefighter);
    !clear_needs_return(Firefighter);
    .send(Firefighter, tell, dispatch(X,Y)).

// Send an idle firefighter back to the station when no fire is assignable.
+!dispatch_next : available(Firefighter) & needs_return(Firefighter) &
    not fire_score(Firefighter,_,_,_) <-
    -available(Firefighter);
    -needs_return(Firefighter);
    .send(Firefighter, tell, return_to_station).

// Do nothing when no dispatch or return task is currently applicable.
+!dispatch_next <-
    true.

// Recover from a failed dispatch-loop goal by waiting and retrying.
-!dispatch_loop <-
    .wait(200);
    !dispatch_loop.