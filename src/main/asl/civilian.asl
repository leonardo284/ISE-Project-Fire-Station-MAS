// Start patrolling and occasionally decide to report a nearby fire.
!start.

// Patrol by moving randomly, then sometimes attempt to report a fire.
+!start <-
    !patrol.

+!patrol <-
    move(random);
    .random(R);
    if (R < 0.15) {
        !report_fire
    };
    .wait(300);
    !patrol.

-!patrol <-
    .wait(300);
    !patrol.

// Choose a neighbouring grid cell and delegate the report action.
+!report_fire : at(X,Y) & grid(W,H) <-
    .random(R);
    if (R < 0.25) {
        if (X > 0) {
            FX = X - 1;
            !report_at(FX,Y)
        } else {
            FX = X + 1;
            !report_at(FX,Y)
        }
    } else {
        if (R < 0.5) {
            if (X < W - 1) {
                FX = X + 1;
                !report_at(FX,Y)
            } else {
                FX = X - 1;
                !report_at(FX,Y)
            }
        } else {
            if (R < 0.75) {
                if (Y > 0) {
                    FY = Y - 1;
                    !report_at(X,FY)
                } else {
                    FY = Y + 1;
                    !report_at(X,FY)
                }
            } else {
                if (Y < H - 1) {
                    FY = Y + 1;
                    !report_at(X,FY)
                } else {
                    FY = Y - 1;
                    !report_at(X,FY)
                }
            }
        }
    }.

// Report the selected position to the environment and notify the dispatcher.
+!report_at(X,Y) <-
    report_fire(X,Y);
    .send(dispatcher, tell, fire_report(X,Y)).

// Ignore a failed report attempt and continue the patrol.
-!report_at(_,_) <-
    true.

// A failed report goal has no further recovery action.
-!report_fire <-
    true.