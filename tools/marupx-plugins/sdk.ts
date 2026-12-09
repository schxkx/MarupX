export type Json = null | boolean | number | string | Json[] | {[key:string]:Json};
export type Snapshot = {kind:"profile";id:string;firstName:string;lastName:string} | {kind:"chat";id:string;title:string;chatType:"private"|"group"|"supergroup"|"channel"};
export interface PluginInput {event:string;state:Json;telegram:Snapshot|null}
export type LayoutElement = {type:"heading"|"text";text:string} | {type:"divider"} | {type:"progress";value:number};
export interface PluginScreen {title:string;text:string;elements?:LayoutElement[];buttons?:{label:string;event:string}[];state?:Json}
export interface Manifest {api:1;id:string;name:string;button:string;action:"show_text"|"toggle_silent_send"|"toggle_reaction_shortcut"|"run_js"|"run_ui"|"run_profile_ui"|"run_chat_ui";text:string}
