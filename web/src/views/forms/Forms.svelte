<script lang="ts">
  import { ui } from '../../lib/ui.svelte'
  import GameForm from './GameForm.svelte'
  import NewGame from './NewGame.svelte'
  import ProjectForm from './ProjectForm.svelte'
  import RhythmForm from './RhythmForm.svelte'
  import WishForm from './WishForm.svelte'
</script>

{#if ui.form}
  {#key ui.form}
    {const f = ui.form}
    {#if f.kind === 'project'}<ProjectForm id={f.id} from={f.from} />
    {:else if f.kind === 'rhythm'}<RhythmForm id={f.id} from={f.from} />
    {:else if f.kind === 'wish'}<WishForm id={f.id} from={f.from} text={f.text} />
    {:else if f.id}<GameForm id={f.id} from={f.from} />
    {:else}<NewGame from={f.from} />{/if}
  {/key}
{/if}
