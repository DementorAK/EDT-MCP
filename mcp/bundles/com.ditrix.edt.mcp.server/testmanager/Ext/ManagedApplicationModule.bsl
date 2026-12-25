// The EDT-MCP test manager. It runs in a service infobase of its own, takes commands from the plugin over a
// loopback long poll and drives the client under test through the platform's TestedApplication objects.
// Nothing here is installed into the infobase under test.

Var Tested, Server, Token, Stopped, Failures;

Procedure OnStart()
	Reader = New TextReader(LaunchParameter, TextEncoding.UTF8); // port, then token
	Port = Number(Reader.ReadLine());
	Token = Reader.ReadLine();
	Reader.Close();
	Server = New HTTPConnection("127.0.0.1", Port, , , , 60);
	Stopped = False;
	Failures = 0;
	AttachIdleHandler("PollCommands", 0.1, True);
EndProcedure

Procedure PollCommands() Export
	Try
		// Several commands in one turn, so that not every one of them pays the idle handler's delay.
		For Count = 1 To 50 Do
			Answer = Server.Get(NewRequest("/next"));
			If Answer.StatusCode <> 200 Then
				Break;
			EndIf;
			Command = FromJSON(Answer.GetBodyAsString("UTF-8"));
			Result = NewRequest("/result");
			Result.SetBodyFromString(ToJSON(Process(Command)), "UTF-8", ByteOrderMarkUsage.DontUse);
			Server.Post(Result);
			If Stopped Then
				Exit(False);
				Return;
			EndIf;
		EndDo;
		Failures = 0;
	Except
		Failures = Failures + 1;
		If Failures > 5 Then
			Exit(False); // EDT is gone
			Return;
		EndIf;
		AttachIdleHandler("PollCommands", 1, True);
		Return;
	EndTry;
	AttachIdleHandler("PollCommands", 0.1, True);
EndProcedure

Function NewRequest(Path)
	Request = New HTTPRequest(Path);
	Request.Headers.Insert("Authorization", "Bearer " + Token);
	Return Request;
EndFunction

Function Process(Command)
	Answer = New Structure("id, ok", Command["id"], True);
	Try
		Args = Command["args"];
		If Command["op"] = "stop" Then
			Stopped = True;
			Answer.Insert("result", True);
		ElsIf Command["op"] = "connect" Then
			Tested = Undefined;
			Application = New TestedApplication("127.0.0.1", Format(Args["port"], "NG=0"));
			Application.Connect();
			Tested = Application;
			Answer.Insert("result", State());
		ElsIf Command["op"] = "read" Then
			Answer.Insert("result", Read(Args));
		ElsIf Command["op"] = "act" Then
			Answer.Insert("result", Act(Args));
		Else
			Raise "Unknown operation " + Command["op"];
		EndIf;
	Except
		Answer.ok = False;
		Answer.Insert("error", BriefErrorDescription(ErrorInfo()));
		If Tested <> Undefined Then
			Try
				Answer.Insert("state", State());
			Except
				Answer.Insert("connectionLost", True);
			EndTry;
		EndIf;
	EndTry;
	Return Answer;
EndFunction

// Windows ----------------------------------------------------------------------------------------------------

Function State()
	Active = Tested.GetActiveWindow();
	Result = New Structure("activeWindow, windows, messages", Undefined, New Array, New Array);
	For Each Window In Tested.GetChildObjects() Do
		Item = New Structure("title", Window.Caption);
		If Window.IsMain Then
			Item.Insert("main", True);
		EndIf;
		If Window = Active Then
			Item.Insert("active", True);
			Result.activeWindow = Window.Caption;
		EndIf;
		Result.windows.Add(Item);
	EndDo;
	If Active <> Undefined Then
		Try
			For Each Text In Active.GetUserMessageTexts() Do
				Result.messages.Add(Text);
			EndDo;
		Except
			// A window without a message panel.
		EndTry;
		If Not Active.IsMain Then
			Dialog = Dialog(Active);
			If Dialog <> Undefined Then
				Result.Insert("dialog", Dialog);
			EndIf;
		EndIf;
	EndIf;
	Return Result;
EndFunction

// A platform question or warning has no named form items to work with: texts and buttons describe it fully.
Function Dialog(Window)
	If Window.FindObject(Type("TestedFormField")) <> Undefined
		Or Window.FindObject(Type("TestedFormTable")) <> Undefined Then
		Return Undefined;
	EndIf;
	Texts = New Array;
	For Each Decoration In Window.FindObjects(Type("TestedFormDecoration")) Do
		// The platform's own spacers and icons are titled with their names.
		If Not IsBlankString(Decoration.TitleText) And Decoration.TitleText <> Decoration.Name Then
			Texts.Add(Decoration.TitleText);
		EndIf;
	EndDo;
	Buttons = New Array;
	For Each Button In Window.FindObjects(Type("TestedFormButton")) Do
		If Button.CurrentVisible() Then
			Buttons.Add(Button.TitleText);
		EndIf;
	EndDo;
	Return New Structure("title, texts, buttons", Window.Caption, Texts, Buttons);
EndFunction

Function TargetWindow(Args)
	Title = Args["window"];
	If Title = Undefined Then
		Active = Tested.GetActiveWindow();
		If Active = Undefined Then
			Raise "The client has no active window";
		EndIf;
		Return Active;
	EndIf;
	Found = New Array;
	Titles = New Array;
	For Each Window In Tested.GetChildObjects() Do
		Titles.Add("'" + Window.Caption + "'");
		If Window.Caption = Title Then
			Found.Add(Window);
		EndIf;
	EndDo;
	If Found.Count() = 1 Then
		Return Found[0];
	EndIf;
	Raise StrTemplate("%1 windows are titled '%2'. Open windows: %3", Found.Count(), Title, StrConcat(Titles, ", "));
EndFunction

// The sections and commands of the main window are not among its child objects.
Function CommandInterface(Window)
	If Not Window.IsMain Then
		Return Undefined;
	EndIf;
	Try
		Return Window.GetCommandInterface();
	Except
		Return Undefined;
	EndTry;
EndFunction

Function MainWindow()
	For Each Window In Tested.GetChildObjects() Do
		If Window.IsMain Then
			Return Window;
		EndIf;
	EndDo;
	Raise "The client has no main window";
EndFunction

// Form elements ----------------------------------------------------------------------------------------------

Function FindElement(Window, Args)
	Name = Args["element"];
	Title = Args["title"];
	If Name <> Undefined Then
		Found = Window.FindObjects(, , Name);
	Else
		Found = Window.FindObjects(, Title);
		Commands = CommandInterface(Window);
		If Found.Count() = 0 And Commands <> Undefined Then
			Found = Commands.FindObjects(, Title);
		EndIf;
	EndIf;
	Visible = New Array;
	For Each Element In Found Do
		If Name = Undefined And (TypeOf(Element) = Type("TestedForm") Or TypeOf(Element) = Type("TestedFormGroup")) Then
			Continue; // a title names what can be pressed or filled in, not the area around it
		EndIf;
		If Shown(Element) Then
			Visible.Add(Element);
		EndIf;
	EndDo;
	If Visible.Count() = 1 Then
		Return Visible[0];
	EndIf;
	What = ?(Name = Undefined, "titled '" + Title + "'", "named '" + Name + "'");
	If Visible.Count() = 0 And Found.Count() > 0 Then
		Raise StrTemplate("The element %1 in window '%2' is hidden", What, Window.Caption);
	EndIf;
	If Visible.Count() = 0 Then
		Raise StrTemplate("No element %1 in window '%2'", What, Window.Caption);
	EndIf;
	Names = New Array;
	For Each Element In Visible Do
		Names.Add(StrTemplate("%1 '%2'", TypeName(Element), Element.Name));
	EndDo;
	Raise StrTemplate("%1 elements %2 in window '%3': %4", Visible.Count(), What, Window.Caption, StrConcat(Names, ", "));
EndFunction

Function Shown(Element)
	Try
		Return Element.CurrentVisible();
	Except
		Return True; // a form and the parts of a command interface have no visibility of their own
	EndTry;
EndFunction

Function TypeName(Element)
	ElementType = TypeOf(Element);
	If ElementType = Type("TestedForm") Then
		Return "form";
	ElsIf ElementType = Type("TestedFormField") Then
		Return "field";
	ElsIf ElementType = Type("TestedFormButton") Then
		Return "button";
	ElsIf ElementType = Type("TestedFormTable") Then
		Return "table";
	ElsIf ElementType = Type("TestedFormGroup") Then
		Return "group";
	ElsIf ElementType = Type("TestedFormDecoration") Then
		Return "decoration";
	ElsIf ElementType = Type("TestedCommandInterfaceButton") Then
		Return "commandButton";
	ElsIf ElementType = Type("TestedCommandInterfaceGroup") Then
		Return "commandGroup";
	ElsIf ElementType = Type("TestedWindowCommandInterface") Then
		Return "commandInterface";
	EndIf;
	Return String(ElementType);
EndFunction

Function Describe(Parent, Args, Budget)
	Items = New Array;
	For Each Element In Parent.GetChildObjects() Do
		IsShown = Shown(Element);
		If Not IsShown And Args["hidden"] <> True Then
			Continue;
		EndIf;
		If Budget.left = 0 Then
			Budget.truncated = True;
			Break;
		EndIf;
		Budget.left = Budget.left - 1;
		Items.Add(DescribeElement(Element, IsShown, Args, Budget));
	EndDo;
	Return Items;
EndFunction

Function DescribeElement(Element, IsShown, Args, Budget)
	Kind = TypeName(Element);
	Item = New Structure("type", Kind);
	If Kind = "form" Then
		Put(Item, "name", Element.FormName);
	Else
		Try
			Put(Item, "name", Element.Name);
		Except
			// Command interface parts have no name.
		EndTry;
	EndIf;
	Try
		Put(Item, "title", Element.TitleText);
	Except
		// A form has its window's title.
	EndTry;
	If Not IsShown Then
		Item.Insert("visible", False);
	EndIf;
	If Kind = "field" Or Kind = "button" Then
		Try
			If Not Element.CurrentEnable() Then
				Item.Insert("enabled", False);
			EndIf;
		Except
			// Unknown is not reported.
		EndTry;
	EndIf;
	If Kind = "field" Then
		Item.Insert("kind", String(Element.Type));
		// A column belongs to the table's rows, which are read separately.
		If Args["inTable"] <> True Then
			Try
				Item.Insert("value", Element.GetDataPresentation());
			Except
				// A field without a text presentation, for example a chart.
			EndTry;
		EndIf;
	EndIf;
	If Kind <> "field" And Kind <> "button" And Kind <> "decoration" And Kind <> "commandButton" Then
		Inner = Args;
		If Kind = "table" Then
			Inner = New Map;
			Inner.Insert("hidden", Args["hidden"]);
			Inner.Insert("inTable", True);
		EndIf;
		Children = Describe(Element, Inner, Budget);
		If Children.Count() > 0 Then
			Item.Insert("items", Children);
		EndIf;
	EndIf;
	Return Item;
EndFunction

Procedure Put(Item, Key, Value)
	If Not IsBlankString(Value) Then
		Item.Insert(Key, Value);
	EndIf;
EndProcedure

// Reading ----------------------------------------------------------------------------------------------------

Function Read(Args)
	Window = TargetWindow(Args);
	Result = State();
	Result.Insert("window", Window.Caption);
	If Args["element"] <> Undefined Then
		Table = FindElement(Window, Args);
		If TypeName(Table) <> "table" Then
			Raise StrTemplate("The element '%1' is a %2, not a table", Args["element"], TypeName(Table));
		EndIf;
		ReadRows(Table, Args, Result);
	Else
		Budget = New Structure("left, truncated", Args["limit"], False);
		Items = Describe(Window, Args, Budget);
		Commands = CommandInterface(Window);
		If Commands <> Undefined Then
			For Each Item In Describe(Commands, Args, Budget) Do
				Items.Add(Item);
			EndDo;
		EndIf;
		Result.Insert("items", Items);
		Result.Insert("truncated", Budget.truncated);
	EndIf;
	Return Result;
EndFunction

// Reading moves the current row, as scrolling through the list by hand would.
Procedure ReadRows(Table, Args, Result)
	Columns = Args["columns"];
	If Columns = Undefined Then
		Columns = New Array;
		CollectColumns(Table, Columns);
	EndIf;
	Rows = New Array;
	Result.Insert("columns", Columns);
	Result.Insert("rows", Rows);
	Result.Insert("truncated", False);
	Try
		Table.GotoFirstRow();
	Except
		Return; // no rows
	EndTry;
	While True Do
		Row = New Map;
		For Each Column In Columns Do
			Try
				Row.Insert(Column, Table.GetCellText(Column));
			Except
				If Args["columns"] <> Undefined Then
					Raise;
				EndIf;
			EndTry;
		EndDo;
		If Row.Count() = 0 Then
			Return;
		EndIf;
		Rows.Add(Row);
		Try
			Table.GotoNextRow();
		Except
			Return; // that was the last row
		EndTry;
		If Rows.Count() = Args["limit"] Then
			Result.truncated = True;
			Return;
		EndIf;
	EndDo;
EndProcedure

Procedure CollectColumns(Parent, Columns)
	For Each Element In Parent.GetChildObjects() Do
		If TypeName(Element) = "field" Then
			If Shown(Element) Then
				Columns.Add(Element.Name);
			EndIf;
		ElsIf TypeName(Element) = "group" Then
			CollectColumns(Element, Columns);
		EndIf;
	EndDo;
EndProcedure

// Actions ----------------------------------------------------------------------------------------------------

Function Act(Args)
	Action = Args["action"];
	Value = Undefined;
	If Action = "open" Then
		MainWindow().ExecuteCommand(Args["link"]);
	ElsIf Action = "close" Then
		Window = TargetWindow(Args);
		If Window.IsMain Then
			Raise "Only the main window is open here, and closing it ends the client. Use terminate_launch for that";
		EndIf;
		Window.Close();
	Else
		Window = TargetWindow(Args);
		Element = FindElement(Window, Args);
		If Action = "click" Then
			Element.Click();
		ElsIf Action = "input" Then
			Element.Activate();
			Element.InputText(Args["value"]);
			Value = Commit(Window, Element);
		ElsIf Action = "clear" Then
			Element.Activate();
			Element.Clear();
			Value = Commit(Window, Element);
		ElsIf Action = "toggle" Then
			Element.SetCheck();
			Value = Presentation(Element);
		ElsIf Action = "select" Then
			Element.Activate();
			If Element.Type = FormFieldType.RadioButtonField Then
				Element.SelectOption(Args["value"]);
			Else
				Element.ExecuteChoiceFromChoiceList(Args["value"]);
			EndIf;
			Value = Presentation(Element);
		ElsIf Action = "choose" Then
			Element.Activate();
			Element.StartChoosing();
		ElsIf Action = "goToRow" Then
			GoToRow(Element, Args);
		ElsIf Action = "openRow" Then
			If Args["row"] <> Undefined Then
				GoToRow(Element, Args);
			EndIf;
			Element.Choose();
		ElsIf Action = "addRow" Then
			Element.AddRow();
		ElsIf Action = "editRow" Then
			If Args["row"] <> Undefined Then
				GoToRow(Element, Args);
			EndIf;
			Element.ChangeRow();
		ElsIf Action = "endEditRow" Then
			// Leaving the last column ends the editing already.
			If Element.CurrentModeIsEdit() Then
				Element.EndEditRow(Args["value"] = "cancel");
			EndIf;
		Else
			Raise "Unknown action " + Action;
		EndIf;
	EndIf;
	Result = State();
	If Value <> Undefined Then
		Result.Insert("value", Value);
	EndIf;
	Return Result;
EndFunction

// Leaving the field is what makes the client accept the text and run the form's handlers.
Function Commit(Window, Element)
	Form = Window.FindObject(Type("TestedForm"));
	Form.GotoNextItem();
	Value = Presentation(Element);
	If Value = Undefined Then
		// A table cell stops being a field as soon as it is left; its text is then the table's.
		For Each Table In Window.FindObjects(Type("TestedFormTable")) Do
			If Table.FindObject(, , Element.Name) <> Undefined Then
				Try
					Value = Table.GetCellText(Element.Name);
				Except
					// The table has no current row.
				EndTry;
			EndIf;
		EndDo;
	EndIf;
	Return Value;
EndFunction

Function Presentation(Element)
	Try
		Return Element.GetDataPresentation();
	Except
		Return Undefined;
	EndTry;
EndFunction

Procedure GoToRow(Table, Args)
	Description = New Map;
	For Each Cell In Args["row"] Do
		// The platform looks the row up by column titles, while the rows are read by element names.
		Column = Table.FindObject(Type("TestedFormField"), , Cell.Key);
		If Column = Undefined Then
			Raise StrTemplate("The table '%1' has no column element named '%2'", Table.Name, Cell.Key);
		EndIf;
		Description.Insert(Column.TitleText, Cell.Value);
	EndDo;
	Table.GotoFirstRow();
	If Not Table.GotoRow(Description) Then
		Raise StrTemplate("No row of the table '%1' matches the given cells", Table.Name);
	EndIf;
EndProcedure

// JSON -------------------------------------------------------------------------------------------------------

Function ToJSON(Value)
	Writer = New JSONWriter;
	Writer.SetString();
	WriteJSON(Writer, Value);
	Return Writer.Close();
EndFunction

Function FromJSON(Text)
	Reader = New JSONReader;
	Reader.SetString(Text);
	Return ReadJSON(Reader, True);
EndFunction
