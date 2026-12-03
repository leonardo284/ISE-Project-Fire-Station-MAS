+dispatch(X,Y)[source(dispatcher)] <-
    -dispatch(X,Y)[source(dispatcher)];
    !clear_retries(X,Y);
    !clear_on_fire(X,Y);
    +on_fire(X,Y);
    !attend(X,Y).

+return_to_station[source(dispatcher)] <-
    -return_to_station[source(dispatcher)];
    !go_home;
    .send(dispatcher, tell, station_ready).

+!attend(X,Y) : at(CX,CY) & water_level(W) & water_capacity(Capacity) & water_cost(Cost) &
    home(BX,BY) & grid(GW,GH) & occupied(Occupied) & fire(X,Y) <-
    .plan_fire(CX,CY,W,Capacity,Cost,X,Y,BX,BY,GW,GH,Occupied,Plan);
    !execute_plan(Plan,X,Y).

+!attend(X,Y) : not fire(X,Y) <-
    !clear_retries(X,Y);
    -on_fire(X,Y);
    .send(dispatcher, tell, extinguished(X,Y)).

+!clear_retries(X,Y) : retries(X,Y,N) <-
    -retries(X,Y,N).

+!clear_retries(_,_) <-
    true.

+!clear_on_fire(X,Y) : on_fire(X,Y) <-
    -on_fire(X,Y).

+!clear_on_fire(_,_) <-
    true.

+!execute_plan([],_,_) <-
    true.

+!execute_plan([move(X1,Y1,X2,Y2)|Rest],X,Y) <-
    move(X1,Y1,X2,Y2,X,Y);
    !execute_plan(Rest,X,Y).

+!execute_plan([refill|Rest],X,Y) <-
    refill;
    .wait(50);
    !continue_after_refill(Rest,X,Y).

+!execute_plan([extinguish(X,Y)|_Rest],X,Y) <-
    extinguish(X,Y);
    !clear_retries(X,Y);
    -on_fire(X,Y);
    .send(dispatcher, tell, extinguished(X,Y)).

+!continue_after_refill(Rest,X,Y) : water_level(W) & water_capacity(Capacity) & W >= Capacity <-
    !execute_plan(Rest,X,Y).

-!execute_plan(_Plan,X,Y) : retries(X,Y,N) & N >= 2 <-
    -retries(X,Y,N);
    !clear_on_fire(X,Y);
    .send(dispatcher, tell, task_failed(X,Y)).

-!execute_plan(_Plan,X,Y) : retries(X,Y,N) & N < 2 <-
    -retries(X,Y,N);
    N1 = N + 1;
    +retries(X,Y,N1);
    .wait(50);
    !attend(X,Y).

-!execute_plan(_Plan,X,Y) : not retries(X,Y,_) <-
    +retries(X,Y,1);
    .wait(50);
    !attend(X,Y).

-!attend(X,Y) <-
    !clear_retries(X,Y);
    !clear_on_fire(X,Y);
    .send(dispatcher, tell, task_failed(X,Y)).

+!go_home : at(X,Y) & home(X,Y) <-
    refill;
    .wait(200);
    !confirm_refill.

+!confirm_refill : water_level(W) & water_capacity(Capacity) & W >= Capacity <-
    true.

+!go_home : home(X,Y) & not on_fire(_,_) <-
    move_towards(X,Y);
    .wait(200);
    !go_home.

-!go_home <-
    .send(dispatcher, tell, return_failed);
    true.