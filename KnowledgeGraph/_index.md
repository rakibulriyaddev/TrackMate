---
title: KnowledgeGraph — TrackMate
type: index
---

# KnowledgeGraph — TrackMate

This Obsidian vault documents the TrackMate codebase. Each note corresponds to a source file and explains its purpose, classes, data flow, and connections to other files.

## Structure

- [[Front End/_index|Front End]] — Flutter client (`lib/`)
- [[Backend/_index|Backend]] — Server-side (coming soon)

## App Overview

TrackMate is a real-time location-sharing app. Users can send direct messages or create groups. Inside a group conversation, members can share their GPS location and see each other on a live map.

### Key Flows

1. **App Start** → [[Front End/main|main]] → [[Front End/splash_screen|SplashScreen]] → [[Front End/location_gate|LocationGate]] → [[Front End/app|App]]
2. **Auth** → [[Front End/features/auth/presentation/screens/login_screen|LoginScreen]] / [[Front End/features/auth/presentation/screens/register_screen|RegisterScreen]] → [[Front End/features/auth/presentation/providers/auth_provider|AuthProvider]]
3. **Home** → [[Front End/features/home/presentation/screens/home_screen|HomeScreen]] → conversation list
4. **Conversation** → [[Front End/features/chat/presentation/screens/conversation_screen|ConversationScreen]] → Chat + Map tabs
5. **Group Management** → [[Front End/features/home/presentation/screens/group_manage_screen|GroupManageScreen]]
