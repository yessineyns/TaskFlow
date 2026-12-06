import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/** Root component: just the router. The signed-in layout lives in Shell. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: '<router-outlet />',
})
export class App {}
