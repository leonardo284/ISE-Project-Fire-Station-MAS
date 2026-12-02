!start.

+!start <-
    +available(firefighter);
    +available(firefighter2);
    !dispatch_loop.

+extinguished(_X,_Y)[source(Firefighter)] <-
    -extinguished(_X,_Y)[source(Firefighter)];
    +available(Firefighter);
    +needs_return(Firefighter).

+task_failed(X,Y)[source(Firefighter)] <-
    -task_failed(X,Y)[source(Firefighter)];
    release_fire(X,Y);
    +available(Firefighter);
    !clear_needs_return(Firefighter).

+station_ready[source(Firefighter)] <-
    -station_ready[source(Firefighter)];
    +available(Firefighter);
    !clear_needs_return(Firefighter).

+return_failed[source(Firefighter)] <-
    -return_failed[source(Firefighter)];
    +available(Firefighter);
    !clear_needs_return(Firefighter).

+!clear_needs_return(Firefighter) : needs_return(Firefighter) <-
    -needs_return(Firefighter).

+!clear_needs_return(_) <-
    true.

+!dispatch_loop <-
    .wait(200);
    !dispatch_next;
    !dispatch_loop.

+!dispatch_next : available(Firefighter) & fire_score(Firefighter,X,Y,Score) & fire(X,Y) &
    not (available(Other) & fire_score(Other,_,_,OtherScore) & OtherScore > Score) <-
    reserve_fire(X,Y);
    -available(Firefighter);
    !clear_needs_return(Firefighter);
    .send(Firefighter, tell, dispatch(X,Y)).

+!dispatch_next : available(Firefighter) & needs_return(Firefighter) &
    not fire_score(Firefighter,_,_,_) <-
    -available(Firefighter);
    -needs_return(Firefighter);
    .send(Firefighter, tell, return_to_station).

+!dispatch_next <-
    true.

-!dispatch_loop <-
    .wait(200);
    !dispatch_loop.