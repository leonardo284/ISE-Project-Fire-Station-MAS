// Consume the dispatch message, reset incident state, and attend the assigned fire.
+dispatch(X,Y)[source(dispatcher)] <-
    -dispatch(X,Y)[source(dispatcher)];
    !clear_retries(X,Y);
    !clear_on_fire(X,Y);
    +on_fire(X,Y);
    !attend(X,Y).

// Consume the return request, go to the station, then confirm readiness.
+return_to_station[source(dispatcher)] <-
    -return_to_station[source(dispatcher)];
    !go_home;
    .send(dispatcher, tell, station_ready).

// Plan a route using current position, water, grid, station, and occupied cells.
+!attend(X,Y) : at(CX,CY) & water_level(W) & water_capacity(Capacity) & water_cost(Cost) &
    home(BX,BY) & grid(GW,GH) & occupied(Occupied) & fire(X,Y) <-
    .plan_fire(CX,CY,W,Capacity,Cost,X,Y,BX,BY,GW,GH,Occupied,Plan);
    !execute_plan(Plan,X,Y).

// If the fire is already gone, clear incident state and notify the dispatcher.
+!attend(X,Y) : not fire(X,Y) <-
    !clear_retries(X,Y);
    -on_fire(X,Y);
    .send(dispatcher, tell, extinguished(X,Y)).

// Remove the retry counter for this fire when one exists.
+!clear_retries(X,Y) : retries(X,Y,N) <-
    -retries(X,Y,N).

// Treat an absent retry counter as already cleared.
+!clear_retries(_,_) <-
    true.

// Remove the local on-fire marker when it exists.
+!clear_on_fire(X,Y) : on_fire(X,Y) <-
    -on_fire(X,Y).

// Treat an absent on-fire marker as already cleared.
+!clear_on_fire(_,_) <-
    true.

// An empty plan has no remaining actions.
+!execute_plan([],_,_) <-
    true.

// Execute one planned move and continue with the remaining steps.
+!execute_plan([move(X1,Y1,X2,Y2)|Rest],X,Y) <-
    move(X1,Y1,X2,Y2,X,Y);
    !execute_plan(Rest,X,Y).

// Refill at the station, wait for the percept update, and resume the plan.
+!execute_plan([refill|Rest],X,Y) <-
    refill;
    .wait(50);
    !continue_after_refill(Rest,X,Y).

// Extinguish the target fire, clear incident state, and report success.
+!execute_plan([extinguish(X,Y)|_Rest],X,Y) <-
    extinguish(X,Y);
    !clear_retries(X,Y);
    -on_fire(X,Y);
    .send(dispatcher, tell, extinguished(X,Y)).

// Resume planned actions only after the tank is confirmed full.
+!continue_after_refill(Rest,X,Y) : water_level(W) & water_capacity(Capacity) & W >= Capacity <-
    !execute_plan(Rest,X,Y).

// Stop retrying after the limit and report the task failure.
-!execute_plan(_Plan,X,Y) : retries(X,Y,N) & N >= 2 <-
    -retries(X,Y,N);
    !clear_on_fire(X,Y);
    .send(dispatcher, tell, task_failed(X,Y)).

// Retry the incident when at least one attempt remains.
-!execute_plan(_Plan,X,Y) : retries(X,Y,N) & N < 2 <-
    -retries(X,Y,N);
    N1 = N + 1;
    +retries(X,Y,N1);
    .wait(50);
    !attend(X,Y).

// Start the retry counter when plan execution fails for the first time.
-!execute_plan(_Plan,X,Y) : not retries(X,Y,_) <-
    +retries(X,Y,1);
    .wait(50);
    !attend(X,Y).

// Report failure if no plan can be created for the assigned fire.
-!attend(X,Y) <-
    !clear_retries(X,Y);
    !clear_on_fire(X,Y);
    .send(dispatcher, tell, task_failed(X,Y)).

// Refill at the station and wait until the full-tank percept is observed.
+!go_home : at(X,Y) & home(X,Y) <-
    refill;
    .wait(200);
    !confirm_refill.

// Finish the return procedure once the tank is full.
+!confirm_refill : water_level(W) & water_capacity(Capacity) & W >= Capacity <-
    true.

// Move toward the station and repeat until the firefighter reaches it.
+!go_home : home(X,Y) & not on_fire(_,_) <-
    move_towards(X,Y);
    .wait(200);
    !go_home.

// Notify the dispatcher if returning to the station fails.
-!go_home <-
    .send(dispatcher, tell, return_failed);
    true.